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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Forum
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
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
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
import com.islandos.app.bridge.MindSpaceBridge
import com.islandos.app.data.CalibrationStore
import com.islandos.app.data.IslandStateRepository
import com.islandos.app.extras.AppFilterPickerDialog
import com.islandos.app.model.ActivityType
import com.islandos.app.model.CalibrationSettings
import com.islandos.app.model.ExpandAccentMode
import com.islandos.app.model.FilterMode
import com.islandos.app.model.IdleCutoutShortcut
import com.islandos.app.model.IslandActivity
import com.islandos.app.model.IslandState
import com.islandos.app.model.PillTapAction
import com.islandos.app.model.RippleKind
import com.islandos.app.model.RippleStyle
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
    val rippleTrigger by IslandStateRepository.rippleTrigger.collectAsStateWithLifecycle()
    val activeActivities by IslandStateRepository.activeActivities.collectAsStateWithLifecycle()
    val calibration by calibrationStore.settings.collectAsStateWithLifecycle(
        initialValue = CalibrationSettings.DEFAULT
    )
    val serviceRunning by IslandOverlayService.isRunning.collectAsStateWithLifecycle()
    val listenerConnected by IslandNotificationListener.isConnected.collectAsStateWithLifecycle()

    val clipboardManager = LocalClipboardManager.current
    var lastCrashLog by remember { mutableStateOf(DynamicIslandApp.readLastCrashLog(context)) }
    var permissions by remember { mutableStateOf(readPermissions(context)) }
    var showAppFilterDialog by remember { mutableStateOf(false) }

    // Collapsible section states
    var expandIntelligence by remember { mutableStateOf(true) }
    var expandEffects by remember { mutableStateOf(false) }
    var expandExtras by remember { mutableStateOf(false) }
    var expandMindSpace by remember { mutableStateOf(false) }
    var expandSystemEvents by remember { mutableStateOf(false) }
    var expandBarStyle by remember { mutableStateOf(false) }
    var expandCutout by remember { mutableStateOf(false) }

    val postNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { permissions = readPermissions(context) }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { permissions = readPermissions(context) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = calibrationStore.exportToJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(context, "Settings exported", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "Export failed", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = runCatching {
                    val raw = context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }.orEmpty()
                    calibrationStore.importFromJson(raw)
                }.getOrDefault(false)
                Toast.makeText(
                    context,
                    if (ok) "Settings imported" else "Invalid backup JSON",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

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

    if (showAppFilterDialog) {
        AppFilterPickerDialog(
            filterMode = calibration.appFilterMode,
            selectedPackages = calibration.filteredPackages,
            onTogglePackage = { pkg -> scope.launch { calibrationStore.toggleFilteredPackage(pkg) } },
            onDismiss = { showAppFilterDialog = false },
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(IslandTokens.OledBlack)
            .safeDrawingPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { DashboardHeader(serviceRunning = serviceRunning, activeCount = activeActivities.size) }

        lastCrashLog?.let { logText ->
            item {
                FrostedCard(contentPadding = 14.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Last Crash Log", color = IslandTokens.Red, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(logText.take(1_200), color = IslandTokens.InkSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 12, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(logText))
                                    Toast.makeText(context, "Crash log copied", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = IslandTokens.Lagoon),
                            ) { Text("Copy Log") }
                            TextButton(
                                onClick = {
                                    DynamicIslandApp.clearLastCrashLog(context)
                                    lastCrashLog = null
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = IslandTokens.InkSecondary),
                            ) { Text("Dismiss") }
                        }
                    }
                }
            }
        }

        item {
            LivePreviewCard(
                state = islandState,
                calibration = calibration,
                rippleTrigger = rippleTrigger,
                onOpenActivity = { IslandActionBridge.onOpenSourceApp(context, it) },
            )
        }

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
                            runCatching { IslandOverlayService.start(context) }
                                .onFailure { err ->
                                    Toast.makeText(context, "Could not start overlay: ${err.message}", Toast.LENGTH_LONG).show()
                                }
                        }
                    } else {
                        scope.launch { calibrationStore.setEnabled(false) }
                        runCatching { IslandOverlayService.stop(context) }
                    }
                },
            )
        }

        // Permissions
        item { SectionTitle(title = "Permissions") }
        item {
            FrostedCard {
                PermissionRow(Icons.Rounded.Layers, "Display Over Other Apps", "Draws the Dynamic Island over the camera cutout", permissions.overlayGranted) { openOverlaySettings(context) }
                CardDivider()
                PermissionRow(Icons.Rounded.NotificationsActive, "Notification Access", if (listenerConnected) "Listener connected & watching media" else "Reads calls, UPI, OTP, nav & media", permissions.notificationAccessGranted) { openNotificationListenerSettings(context) }
                CardDivider()
                PermissionRow(Icons.Rounded.BatteryChargingFull, "Unrestricted Battery", "Hardens against OriginOS 6 background kills", permissions.batteryUnrestricted) { openBatteryOptimizationSettings(context) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissions.postNotificationsGranted) {
                    CardDivider()
                    PermissionRow(Icons.Rounded.Security, "Foreground Service Notification", "Required on Android 13+ for persistent status", false) {
                        postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !permissions.bluetoothConnectGranted) {
                    CardDivider()
                    PermissionRow(Icons.Rounded.Bluetooth, "Bluetooth Device Names", "Optional: shows earbud names when connected", false) {
                        bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    }
                }
            }
        }

        // 1. Intelligence Engine (Collapsible)
        item {
            CollapsibleSectionCard(
                title = "Intelligence Engine",
                subtitle = "Blocked today: ${calibration.blockedTodayCount}",
                icon = Icons.Rounded.Psychology,
                accent = IslandTokens.Lagoon,
                expanded = expandIntelligence,
                onToggle = { expandIntelligence = !expandIntelligence },
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.clip(CircleShape).background(IslandTokens.Red.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text("Blocked today: ${calibration.blockedTodayCount}", color = IslandTokens.Red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { scope.launch { calibrationStore.resetBlockedToday() } }) {
                        Text("Reset", color = IslandTokens.InkSecondary, fontSize = 12.sp)
                    }
                }
                EventDivider()
                CompactSwitchRow("Noise Shield", "Scores & blocks spam/marketing promos", calibration.noiseShieldEnabled) { scope.launch { calibrationStore.setNoiseShieldEnabled(it) } }
                EventDivider()
                CompactSwitchRow("UPI / Bank Flash", "INR credit/debit pill (₹+500 / ₹-240)", calibration.upiFlashEnabled) { scope.launch { calibrationStore.setUpiFlashEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Smart Actions", "Meeting Join, PNR/Tracking & Quick Replies", calibration.smartActionsEnabled) { scope.launch { calibrationStore.setSmartActionsEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Message Grouping", "Group rapid chats (+N badge) & Mute 1h", calibration.messageGroupingEnabled) { scope.launch { calibrationStore.setMessageGroupingEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Thermal Alert (≥ 42°C)", "Throttled warning (10-min cooldown)", calibration.thermalAlertEnabled) { scope.launch { calibrationStore.setThermalAlertEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Commute / Ride Lock", "Pin Maps, Uber, Rapido & Ola on top", calibration.commuteLockEnabled) { scope.launch { calibrationStore.setCommuteLockEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Sleep / Night Intelligence", "Auto-dim & quiet auto-expand (${calibration.sleepStartHour}:00–${calibration.sleepEndHour}:00)", calibration.sleepModeEnabled) { scope.launch { calibrationStore.setSleepModeEnabled(it) } }
                if (calibration.sleepModeEnabled) {
                    CalibrationSlider("Night Start Hour", calibration.sleepStartHour, 0f..23f, "h") { scope.launch { calibrationStore.setSleepStartHour(it) } }
                    CalibrationSlider("Night End Hour", calibration.sleepEndHour, 0f..23f, "h") { scope.launch { calibrationStore.setSleepEndHour(it) } }
                }
            }
        }

        // 2. Ripple & Visual Effects (Collapsible)
        item {
            CollapsibleSectionCard(
                title = "Ripple & Visual Effects",
                subtitle = "Style: ${calibration.rippleStyle.label}",
                icon = Icons.Rounded.WaterDrop,
                accent = IslandTokens.Sky,
                expanded = expandEffects,
                onToggle = { expandEffects = !expandEffects },
            ) {
                CompactSwitchRow("Radial Energy Ripples", "Charging, UPI, action & MindSpace waves", calibration.rippleEnabled) { scope.launch { calibrationStore.setRippleEnabled(it) } }
                Spacer(modifier = Modifier.height(6.dp))
                OptionSelectorRow("Ripple Style", RippleStyle.entries.map { it.name to it.label }, calibration.rippleStyle.name) { key ->
                    RippleStyle.entries.firstOrNull { it.name == key }?.let { style ->
                        scope.launch { calibrationStore.setRippleStyle(style) }
                        IslandStateRepository.triggerRipple(RippleKind.MINDSPACE_SAVED)
                    }
                }
                EventDivider()
                CompactSwitchRow("OLED Burn-in Shift", "Moves idle pill 1–2 px every 3 min", calibration.burnInProtectionEnabled) { scope.launch { calibrationStore.setBurnInProtectionEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Smart Auto-Dimming", "Softens border glow at low brightness", calibration.autoDimEnabled) { scope.launch { calibrationStore.setAutoDimEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Frosted Backdrop Blur", "Android 12+ RenderEffect behind card", calibration.frostedBlurEnabled) { scope.launch { calibrationStore.setFrostedBlurEnabled(it) } }
            }
        }

        // 3. Out-of-Notch & Pro Extras (Collapsible)
        item {
            CollapsibleSectionCard(
                title = "Out-of-Notch & Pro Extras",
                subtitle = "Edge bar, chip, telemetry & backup",
                icon = Icons.Rounded.OpenInFull,
                accent = IslandTokens.Purple,
                expanded = expandExtras,
                onToggle = { expandExtras = !expandExtras },
            ) {
                CompactSwitchRow("Top 2px Edge Progress Bar", "Thin line for downloads, timers & media", calibration.edgeProgressBarEnabled) { scope.launch { calibrationStore.setEdgeProgressBarEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Edge Lighting Glow", "Animated border glow for calls/UPI/charge", calibration.edgeLightingEnabled) { scope.launch { calibrationStore.setEdgeLightingEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Detachable Floating Chip", "Pin active timer/call/speed anywhere", calibration.detachableChipEnabled) { scope.launch { calibrationStore.setDetachableChipEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Status Micro-Telemetry", "Tiny speed / wattage / temp / AP chip", calibration.statusMicroTelemetryEnabled) { scope.launch { calibrationStore.setStatusMicroTelemetryEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Charging Wattage & Temp", "Shows W & °C when plugged in", calibration.telemetryChargingEnabled) { scope.launch { calibrationStore.setTelemetryChargingEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Live Internet Speed Pill", "Shows KB/s or MB/s during downloads", calibration.telemetrySpeedEnabled) { scope.launch { calibrationStore.setTelemetrySpeedEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Hotspot Client Counter", "Includes connected devices in telemetry", calibration.telemetryHotspotEnabled) { scope.launch { calibrationStore.setTelemetryHotspotEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Mic / Camera Privacy Dot", "Live privacy indicator pill", calibration.telemetryPrivacyEnabled) { scope.launch { calibrationStore.setTelemetryPrivacyEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Clipboard Quick Pill", "Share / Open Link / Save on copy", calibration.clipboardPillEnabled) { scope.launch { calibrationStore.setClipboardPillEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Album-Art Palette Tint", "Match Media card & EQ to cover art", calibration.paletteTintEnabled) { scope.launch { calibrationStore.setPaletteTintEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Pill Horizontal Swipe", "Skip track or cycle notifications", calibration.pillSwipeEnabled) { scope.launch { calibrationStore.setPillSwipeEnabled(it) } }
                EventDivider()
                CompactSwitchRow("Fullscreen / Landscape Hide", "Auto-hide overlay in games & video", calibration.fullscreenAutoHide) { scope.launch { calibrationStore.setFullscreenAutoHide(it) } }

                EventDivider()
                Text("Idle Cutout Shortcuts", color = IslandTokens.InkPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                ScrollableOptionRow("Single Tap", IdleCutoutShortcut.entries.map { it.name to it.label }, calibration.idleSingleTap.name) { key ->
                    IdleCutoutShortcut.entries.firstOrNull { it.name == key }?.let { scope.launch { calibrationStore.setIdleSingleTap(it) } }
                }
                Spacer(modifier = Modifier.height(6.dp))
                ScrollableOptionRow("Double Tap", IdleCutoutShortcut.entries.map { it.name to it.label }, calibration.idleDoubleTap.name) { key ->
                    IdleCutoutShortcut.entries.firstOrNull { it.name == key }?.let { scope.launch { calibrationStore.setIdleDoubleTap(it) } }
                }
                Spacer(modifier = Modifier.height(6.dp))
                ScrollableOptionRow("Long Press", IdleCutoutShortcut.entries.map { it.name to it.label }, calibration.idleLongPress.name) { key ->
                    IdleCutoutShortcut.entries.firstOrNull { it.name == key }?.let { scope.launch { calibrationStore.setIdleLongPress(it) } }
                }

                EventDivider()
                OptionSelectorRow("Per-App Filter Mode", FilterMode.entries.map { it.name to it.label }, calibration.appFilterMode.name) { key ->
                    FilterMode.entries.firstOrNull { it.name == key }?.let { scope.launch { calibrationStore.setAppFilterMode(it) } }
                }
                Spacer(modifier = Modifier.height(8.dp))
                TestTriggerButton(
                    label = "Choose Apps (${calibration.filteredPackages.size} selected)",
                    icon = Icons.Rounded.FilterList,
                    accent = IslandTokens.Lagoon,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showAppFilterDialog = true },
                )

                EventDivider()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TestTriggerButton(
                        label = "Export JSON",
                        icon = Icons.Rounded.Download,
                        accent = IslandTokens.Sky,
                        modifier = Modifier.weight(1f),
                        onClick = { exportJsonLauncher.launch("dynamic_island_backup.json") },
                    )
                    TestTriggerButton(
                        label = "Import JSON",
                        icon = Icons.Rounded.Upload,
                        accent = IslandTokens.Green,
                        modifier = Modifier.weight(1f),
                        onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/plain")) },
                    )
                }
            }
        }

        // 4. MindSpace Bridge (Collapsible)
        item {
            CollapsibleSectionCard(
                title = "MindSpace Bridge",
                subtitle = "Default: ${calibration.mindSpaceDefaultFolder}",
                icon = Icons.Rounded.AutoAwesome,
                accent = IslandTokens.Lagoon,
                expanded = expandMindSpace,
                onToggle = { expandMindSpace = !expandMindSpace },
            ) {
                CompactSwitchRow("Enable MindSpace Bridge", "Routes UPI, links, meetings & notes", calibration.mindSpaceEnabled) { scope.launch { calibrationStore.setMindSpaceEnabled(it) } }
                Spacer(modifier = Modifier.height(8.dp))
                ScrollableOptionRow(
                    title = "Default Folder",
                    options = MindSpaceBridge.FOLDERS.map { it to it },
                    selectedKey = calibration.mindSpaceDefaultFolder,
                    onSelect = { folder -> scope.launch { calibrationStore.setMindSpaceDefaultFolder(folder) } },
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TestTriggerButton(
                        label = "Test Save",
                        icon = Icons.Rounded.AutoAwesome,
                        accent = IslandTokens.Lagoon,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            MindSpaceBridge.saveItem(
                                context = context,
                                title = "DynamicIslandOS Idea",
                                content = "Saved directly from DynamicIslandOS MindSpace Bridge test.",
                                targetFolder = calibration.mindSpaceDefaultFolder,
                            )
                        },
                    )
                    TestTriggerButton(
                        label = "Brain Drop",
                        icon = Icons.Rounded.Mic,
                        accent = IslandTokens.Pink,
                        modifier = Modifier.weight(1f),
                        onClick = { MindSpaceBridge.launchQuickBrainDrop(context, calibration.mindSpaceDefaultFolder) },
                    )
                }
            }
        }

        // Android System Events (Collapsible)
        item {
            CollapsibleSectionCard(
                title = "Android System Events",
                subtitle = "Battery, BT, ringer, torch, OTP & nav",
                icon = Icons.Rounded.NotificationsActive,
                accent = IslandTokens.Green,
                expanded = expandSystemEvents,
                onToggle = { expandSystemEvents = !expandSystemEvents },
            ) {
                EventToggleRow(Icons.Rounded.BatteryChargingFull, IslandTokens.Green, "Battery & Charging", "Plug-in, fast charge, full 100%, low", calibration.eventBattery) { scope.launch { calibrationStore.setEventBattery(it) } }
                EventDivider()
                EventToggleRow(Icons.Rounded.Bluetooth, IslandTokens.Sky, "Bluetooth & Headphones", "Earbuds, speakers & wired headset", calibration.eventAudioDevices) { scope.launch { calibrationStore.setEventAudioDevices(it) } }
                EventDivider()
                EventToggleRow(Icons.Rounded.NotificationsOff, IslandTokens.Red, "Ringer Mode Pill", "Silent, Vibrate, and Ring feedback", calibration.eventRingerMode) { scope.launch { calibrationStore.setEventRingerMode(it) } }
                EventDivider()
                EventToggleRow(Icons.Rounded.FlashlightOn, IslandTokens.Yellow, "Flashlight Indicator", "Live torch pill with Off button", calibration.eventFlashlight) { scope.launch { calibrationStore.setEventFlashlight(it) } }
                EventDivider()
                EventToggleRow(Icons.Rounded.AirplanemodeActive, IslandTokens.Orange, "Airplane & Network", "Airplane, No Internet & Back Online", calibration.eventConnectivity) { scope.launch { calibrationStore.setEventConnectivity(it) } }
                EventDivider()
                EventToggleRow(Icons.Rounded.Key, IslandTokens.Lagoon, "OTP Quick-Copy Pill", "4–8 digit verification code copy", calibration.eventOtp) { scope.launch { calibrationStore.setEventOtp(it) } }
                EventDivider()
                EventToggleRow(Icons.Rounded.Navigation, IslandTokens.Blue, "Turn-by-Turn Navigation", "Google Maps, Waze & Mappls + ETA", calibration.eventNavigation) { scope.launch { calibrationStore.setEventNavigation(it) } }
                EventDivider()
                EventToggleRow(Icons.AutoMirrored.Rounded.VolumeUp, IslandTokens.Blue, "Volume Level Pill", "Optional media volume bar", calibration.eventVolume) { scope.launch { calibrationStore.setEventVolume(it) } }
            }
        }

        // Expand Bar Customization (Collapsible)
        item {
            CollapsibleSectionCard(
                title = "Expand Bar Customization",
                subtitle = "${calibration.expandedWidthDp}dp · ${calibration.expandAccentMode.label}",
                icon = Icons.Rounded.Layers,
                accent = IslandTokens.Orange,
                expanded = expandBarStyle,
                onToggle = { expandBarStyle = !expandBarStyle },
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { scope.launch { calibrationStore.resetExpandBarStyle() } }) {
                        Icon(Icons.Rounded.Refresh, null, tint = IslandTokens.Lagoon, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset Style", color = IslandTokens.Lagoon, fontSize = 12.sp)
                    }
                }
                CalibrationSlider("Expanded Width", calibration.expandedWidthDp, 280f..390f, "dp") { scope.launch { calibrationStore.setExpandedWidthDp(it) } }
                CalibrationSlider("Corner Radius", calibration.expandedCornerRadiusDp, 16f..36f, "dp") { scope.launch { calibrationStore.setExpandedCornerRadiusDp(it) } }
                CalibrationSlider("Height Adjustment", calibration.expandedHeightOffsetDp, -16f..36f, "dp") { scope.launch { calibrationStore.setExpandedHeightOffsetDp(it) } }
                CalibrationSlider("Background Opacity", calibration.expandedBgOpacityPercent, 75f..100f, "%") { scope.launch { calibrationStore.setExpandedBgOpacityPercent(it) } }
                CalibrationSlider("Border Glow Opacity", calibration.borderOpacityPercent, 0f..40f, "%") { scope.launch { calibrationStore.setBorderOpacityPercent(it) } }
                Spacer(modifier = Modifier.height(6.dp))
                OptionSelectorRow("Accent Style", ExpandAccentMode.entries.map { it.name to it.label }, calibration.expandAccentMode.name) { key ->
                    ExpandAccentMode.entries.firstOrNull { it.name == key }?.let { scope.launch { calibrationStore.setExpandAccentMode(it) } }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OptionSelectorRow("Banner Auto-Dismiss", listOf("3" to "3s", "6" to "6s", "10" to "10s", "15" to "15s"), calibration.notificationAutoDismissSeconds.toString()) { key ->
                    key.toIntOrNull()?.let { scope.launch { calibrationStore.setNotificationAutoDismissSeconds(it) } }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OptionSelectorRow("Pill Tap Action", PillTapAction.entries.map { it.name to it.label }, calibration.pillTapAction.name) { key ->
                    PillTapAction.entries.firstOrNull { it.name == key }?.let { scope.launch { calibrationStore.setPillTapAction(it) } }
                }
                EventDivider()
                CompactSwitchRow("Auto-Expand Notifications", "Open banners automatically", calibration.autoExpandNotifications) { scope.launch { calibrationStore.setAutoExpandNotifications(it) } }
                EventDivider()
                CompactSwitchRow("Swipe Up to Collapse", "Drag expanded card upward to close", calibration.swipeUpToCollapse) { scope.launch { calibrationStore.setSwipeUpToCollapse(it) } }
                EventDivider()
                CompactSwitchRow("Show Secondary Split Chip", "Top-right badge to switch tasks", calibration.showSecondaryChip) { scope.launch { calibrationStore.setShowSecondaryChip(it) } }
            }
        }

        // Cutout Calibration (Collapsible)
        item {
            CollapsibleSectionCard(
                title = "Cutout Calibration",
                subtitle = "X:${calibration.offsetX} Y:${calibration.offsetY} · ${calibration.pillWidthDp}×${calibration.pillHeightDp}",
                icon = Icons.Rounded.Timer,
                accent = IslandTokens.InkSecondary,
                expanded = expandCutout,
                onToggle = { expandCutout = !expandCutout },
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { scope.launch { calibrationStore.resetCalibration() } }) {
                        Icon(Icons.Rounded.Refresh, null, tint = IslandTokens.Lagoon, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset Cutout", color = IslandTokens.Lagoon, fontSize = 12.sp)
                    }
                }
                CalibrationSlider("X Offset", calibration.offsetX, -120f..120f, "dp") { scope.launch { calibrationStore.setOffsetX(it) } }
                CalibrationSlider("Y Offset", calibration.offsetY, 0f..80f, "dp") { scope.launch { calibrationStore.setOffsetY(it) } }
                CalibrationSlider("Width", calibration.pillWidthDp, 64f..220f, "dp") { scope.launch { calibrationStore.setPillWidthDp(it) } }
                CalibrationSlider("Height", calibration.pillHeightDp, 24f..52f, "dp") { scope.launch { calibrationStore.setPillHeightDp(it) } }
                EventDivider()
                CompactSwitchRow("Show Idle Cutout Pill", "Hide completely when idle", calibration.showIdleCutout) { scope.launch { calibrationStore.setShowIdleCutout(it) } }
            }
        }

        // Mock Test Triggers (All v1.0–v1.3 triggers)
        item { SectionTitle(title = "Mock Test Triggers") }
        item {
            FrostedCard(contentPadding = 12.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TestTriggerButton("UPI", Icons.Rounded.CurrencyRupee, Color(0xFF10B981), Modifier.weight(1f)) { pushMockUpi() }
                        TestTriggerButton("MEET", Icons.Rounded.VideoCall, IslandTokens.Blue, Modifier.weight(1f)) { pushMockMeeting() }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TestTriggerButton("GROUPED MSG", Icons.Rounded.Forum, IslandTokens.Sky, Modifier.weight(1f)) { pushMockGroupedMessage() }
                        TestTriggerButton("THERMAL", Icons.Rounded.Thermostat, IslandTokens.Red, Modifier.weight(1f)) { pushMockThermal() }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TestTriggerButton("DOWNLOAD", Icons.Rounded.Download, IslandTokens.Lagoon, Modifier.weight(1f)) { pushMockDownload() }
                        TestTriggerButton("SPEED", Icons.Rounded.Speed, IslandTokens.Sky, Modifier.weight(1f)) { pushMockSpeed() }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TestTriggerButton("MINDSPACE", Icons.Rounded.AutoAwesome, IslandTokens.Lagoon, Modifier.weight(1f)) {
                            MindSpaceBridge.showSavedConfirmation(calibration.mindSpaceDefaultFolder)
                        }
                        TestTriggerButton("NAV", Icons.Rounded.Navigation, IslandTokens.Blue, Modifier.weight(1f)) { pushMockNavigation() }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TestTriggerButton("MEDIA", Icons.Rounded.MusicNote, IslandTokens.Pink, Modifier.weight(1f)) { pushMockMedia() }
                        TestTriggerButton("TIMER", Icons.Rounded.Timer, IslandTokens.Orange, Modifier.weight(1f)) { pushMockTimer() }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TestTriggerButton("CALL", Icons.Rounded.Call, IslandTokens.CallGreen, Modifier.weight(1f)) { pushMockCall() }
                        TestTriggerButton("SPLIT", Icons.Rounded.Splitscreen, IslandTokens.Purple, Modifier.weight(1f)) { pushMockSplit() }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TestTriggerButton("CHARGE", Icons.Rounded.BatteryChargingFull, IslandTokens.Green, Modifier.weight(1f)) { pushMockBattery() }
                        TestTriggerButton("OTP", Icons.Rounded.Key, IslandTokens.Lagoon, Modifier.weight(1f)) { pushMockOtp() }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TestTriggerButton("BT AUDIO", Icons.Rounded.Bluetooth, IslandTokens.Sky, Modifier.weight(1f)) { pushMockBluetooth() }
                        TestTriggerButton("SILENT", Icons.Rounded.NotificationsOff, IslandTokens.Red, Modifier.weight(1f)) { pushMockRinger() }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TestTriggerButton("TORCH", Icons.Rounded.FlashlightOn, IslandTokens.Yellow, Modifier.weight(1f)) { pushMockFlashlight() }
                        TestTriggerButton("DELIVERY", Icons.Rounded.LocalShipping, IslandTokens.Lagoon, Modifier.weight(1f)) { pushMockDelivery() }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TestTriggerButton("AIRPLANE", Icons.Rounded.AirplanemodeActive, IslandTokens.Orange, Modifier.weight(1f)) { pushMockAirplane() }
                        TestTriggerButton("REC", Icons.Rounded.Mic, IslandTokens.Red, Modifier.weight(1f)) { pushMockRecording() }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TestTriggerButton("EXPAND / COLLAPSE", Icons.Rounded.OpenInFull, IslandTokens.Sky, Modifier.weight(1.3f)) { IslandStateRepository.toggleExpand() }
                        TestTriggerButton("CLEAR", Icons.Rounded.ClearAll, IslandTokens.InkSecondary, Modifier.weight(0.7f)) { IslandStateRepository.clearAll() }
                    }
                }
            }
        }

        // Vivo OriginOS 6 Note
        item {
            FrostedCard(contentPadding = 14.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.WarningAmber, null, tint = IslandTokens.Orange, modifier = Modifier.padding(top = 2.dp).size(18.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Vivo OriginOS 6 Persistence Tip", color = IslandTokens.InkPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Enable Autostart, allow High background power usage in App Info, lock DynamicIslandOS in Recents, and add the Quick Settings tile for 1-tap pause/resume.", color = IslandTokens.InkSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun DashboardHeader(serviceRunning: Boolean, activeCount: Int) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("DynamicIslandOS Pro", style = MaterialTheme.typography.headlineSmall)
            Text("v1.3.0 · Intelligence + MindSpace · $activeCount active", style = MaterialTheme.typography.bodyMedium)
        }
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(if (serviceRunning) IslandTokens.Green.copy(alpha = 0.16f) else IslandTokens.SurfaceElevated)
                .border(1.dp, if (serviceRunning) IslandTokens.Green.copy(alpha = 0.40f) else IslandTokens.FrostedBorder, CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(if (serviceRunning) IslandTokens.Green else IslandTokens.InkTertiary))
            Text(if (serviceRunning) "Live" else "Stopped", color = if (serviceRunning) IslandTokens.Green else IslandTokens.InkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LivePreviewCard(
    state: IslandState,
    calibration: CalibrationSettings,
    rippleTrigger: com.islandos.app.model.RippleTrigger,
    onOpenActivity: (IslandActivity) -> Unit,
) {
    val context = LocalContext.current
    val stateLabel = when (state) {
        is IslandState.Idle -> "Idle"
        is IslandState.Compact -> "Compact · ${state.activity.type.name}"
        is IslandState.Split -> "Split · ${state.primary.type.name} + ${state.secondary.type.name}"
        is IslandState.Expanded -> "Expanded · ${state.activity.type.name}"
    }

    FrostedCard(contentPadding = 16.dp) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("LIVE PREVIEW", color = IslandTokens.InkTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(stateLabel, color = IslandTokens.Lagoon, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(modifier = Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (state is IslandState.Expanded) (194 + maxOf(0, calibration.expandedHeightOffsetDp)).dp else 68.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF16161B)),
            contentAlignment = Alignment.Center,
        ) {
            DynamicIslandComposable(
                state = state,
                calibration = calibration,
                rippleTrigger = rippleTrigger,
                onTap = { IslandStateRepository.toggleExpand() },
                onLongPress = { IslandStateRepository.expand() },
                onSwipeUp = { IslandStateRepository.collapse() },
                onSecondaryTap = { IslandStateRepository.promoteSecondary() },
                onPlayPause = { IslandActionBridge.onPlayPause(it) },
                onSkipNext = { IslandActionBridge.onSkipNext(it) },
                onSkipPrev = { IslandActionBridge.onSkipPrev(it) },
                onSeekMedia = { act, pos -> IslandActionBridge.onSeekMedia(act, pos) },
                onOpenAudioOutput = { IslandActionBridge.onOpenAudioOutputSwitcher(context) },
                onAnswerCall = { IslandActionBridge.onAnswerCall(it) },
                onDeclineCall = { IslandActionBridge.onDeclineCall(it) },
                onDismiss = { IslandActionBridge.onDismiss(it) },
                onOpenActivity = onOpenActivity,
                onCopyOtp = { IslandActionBridge.onCopyOtp(context, it) },
                onQuickReply = { act, reply -> IslandActionBridge.onQuickReply(context, act, reply) },
                onMutePackage1h = { IslandActionBridge.onMutePackage1h(context, it) },
                onSaveToMindSpace = { IslandActionBridge.onSaveToMindSpace(context, it, calibration.mindSpaceDefaultFolder) },
                onOpenUrl = { IslandActionBridge.onOpenUrl(context, it) },
                onShareText = { IslandActionBridge.onShareText(context, it) },
                onCopyText = { text, label -> IslandActionBridge.onCopyClipboard(context, text, label) },
                onCopyTracking = { IslandActionBridge.onCopyTracking(context, it) },
                onDetachActivity = { IslandStateRepository.detachActivity(it) },
                onSwipeHorizontal = { forward -> IslandStateRepository.cycleActivity(forward) },
                onIdleLongPress = { MindSpaceBridge.launchQuickBrainDrop(context, calibration.mindSpaceDefaultFolder) },
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text("Tap expand · Swipe L/R cycle/skip · Swipe up collapse · Pin to detach", color = IslandTokens.InkTertiary, fontSize = 11.sp)
    }
}

@Composable
private fun CollapsibleSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    FrostedCard(contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = IslandTokens.InkPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = IslandTokens.InkSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, tint = IslandTokens.InkSecondary)
        }
        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun ServiceToggleCard(serviceRunning: Boolean, overlayGranted: Boolean, onToggle: (Boolean) -> Unit) {
    FrostedCard(contentPadding = 16.dp) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("System-Wide Overlay", color = IslandTokens.InkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (!overlayGranted) "Grant Display Over Other Apps to activate"
                    else if (serviceRunning) "Foreground service running above status bar"
                    else "Ready to launch overlay service",
                    color = IslandTokens.InkSecondary,
                    fontSize = 13.sp,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = serviceRunning,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = IslandTokens.Green, uncheckedTrackColor = IslandTokens.SurfaceElevated),
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, color = IslandTokens.InkPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun FrostedCard(contentPadding: androidx.compose.ui.unit.Dp = 0.dp, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(IslandTokens.SurfaceCard)
            .border(1.dp, IslandTokens.FrostedBorder, RoundedCornerShape(20.dp))
            .padding(contentPadding),
    ) { content() }
}

@Composable
private fun CardDivider() {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 1.dp, color = IslandTokens.FrostedBorder)
}

@Composable
private fun EventDivider() {
    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), thickness = 1.dp, color = IslandTokens.FrostedBorder)
}

@Composable
private fun PermissionRow(icon: ImageVector, title: String, subtitle: String, granted: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(if (granted) IslandTokens.Green.copy(alpha = 0.16f) else IslandTokens.SurfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (granted) IslandTokens.Green else IslandTokens.InkSecondary, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = IslandTokens.InkPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = IslandTokens.InkSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (granted) {
            Icon(Icons.Rounded.CheckCircle, "Granted", tint = IslandTokens.Green, modifier = Modifier.size(22.dp))
        } else {
            Box(modifier = Modifier.clip(CircleShape).background(IslandTokens.Lagoon.copy(alpha = 0.18f)).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text("Grant", color = IslandTokens.Lagoon, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun CalibrationSlider(label: String, value: Int, valueRange: ClosedFloatingPointRange<Float>, unit: String, onValueChange: (Int) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = IslandTokens.InkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text("$value $unit", color = IslandTokens.Lagoon, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = valueRange,
            colors = SliderDefaults.colors(thumbColor = IslandTokens.Lagoon, activeTrackColor = IslandTokens.Lagoon, inactiveTrackColor = IslandTokens.Track),
        )
    }
}

@Composable
private fun EventToggleRow(icon: ImageVector, accent: Color, title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = IslandTokens.InkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = IslandTokens.InkSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = accent, uncheckedTrackColor = IslandTokens.SurfaceElevated))
    }
}

@Composable
private fun CompactSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = IslandTokens.InkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = IslandTokens.InkSecondary, fontSize = 12.sp)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = IslandTokens.Lagoon, uncheckedTrackColor = IslandTokens.SurfaceElevated))
    }
}

@Composable
private fun OptionSelectorRow(title: String, options: List<Pair<String, String>>, selectedKey: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = IslandTokens.InkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (key, label) ->
                val selected = key == selectedKey
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) IslandTokens.Lagoon.copy(alpha = 0.20f) else IslandTokens.SurfaceElevated)
                        .border(1.dp, if (selected) IslandTokens.Lagoon.copy(alpha = 0.65f) else IslandTokens.FrostedBorder, RoundedCornerShape(10.dp))
                        .clickable { onSelect(key) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = if (selected) IslandTokens.Lagoon else IslandTokens.InkSecondary, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ScrollableOptionRow(title: String, options: List<Pair<String, String>>, selectedKey: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = IslandTokens.InkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (key, label) ->
                val selected = key == selectedKey
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) IslandTokens.Lagoon.copy(alpha = 0.20f) else IslandTokens.SurfaceElevated)
                        .border(1.dp, if (selected) IslandTokens.Lagoon.copy(alpha = 0.65f) else IslandTokens.FrostedBorder, CircleShape)
                        .clickable { onSelect(key) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(label, color = if (selected) IslandTokens.Lagoon else IslandTokens.InkSecondary, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun TestTriggerButton(label: String, icon: ImageVector, accent: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, color = IslandTokens.InkPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// --- Mock Activity Generators ---

private fun pushMockUpi() {
    IslandStateRepository.triggerRipple(RippleKind.UPI_CREDIT)
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:upi",
            type = ActivityType.UPI,
            title = "₹+500",
            subtitle = "Credited by Aarav via UPI · Ref 419283",
            upiAmount = "₹+500",
            statusTag = "credit",
            mindSpaceFolderHint = "Bills & Receipts",
            autoDismissMs = 5_000L,
        )
    )
}

private fun pushMockMeeting() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:meeting",
            type = ActivityType.MEETING,
            title = "Design Sync · 2:30 PM",
            subtitle = "Google Meet starting now",
            meetingUrl = "https://meet.google.com/abc-defg-hij",
            url = "https://meet.google.com/abc-defg-hij",
            mindSpaceFolderHint = "Events",
            autoDismissMs = 15_000L,
        ),
        autoExpand = true,
    )
}

private fun pushMockGroupedMessage() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:grouped",
            type = ActivityType.ALERT,
            title = "Rohan",
            subtitle = "Reaching metro gate in 5 mins!",
            packageName = "com.whatsapp",
            groupKey = "grp:com.whatsapp:rohan",
            groupCount = 4,
            quickReplies = listOf("On my way", "Call in 10m", "OK"),
            autoDismissMs = 10_000L,
        ),
        autoExpand = true,
    )
}

private fun pushMockThermal() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:thermal",
            type = ActivityType.THERMAL,
            title = "42.6°C",
            subtitle = "Device warming up · Pause heavy tasks",
            statusTag = "hot",
            autoDismissMs = 7_000L,
        ),
        autoExpand = true,
    )
}

private fun pushMockDownload() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:download",
            type = ActivityType.DELIVERY,
            title = "DynamicIslandOS.apk",
            subtitle = "68% · 4.2 MB/s",
            progress = 0.68f,
            trackingId = "DL-482910",
            packageName = "com.android.providers.downloads",
        )
    )
}

private fun pushMockSpeed() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:speed",
            type = ActivityType.SPEED,
            title = "12.4 MB/s",
            subtitle = "Live download speed",
            telemetryText = "↓ 12.4 MB/s · ↑ 1.8 MB/s",
            autoDismissMs = 5_000L,
        )
    )
}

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
            trackingId = "PNR4829103847",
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

private fun pushMockSplit() {
    IslandStateRepository.clearAll()
    pushMockMedia()
    pushMockTimer()
}

private fun pushMockBattery() {
    IslandStateRepository.triggerRipple(RippleKind.CHARGING)
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:battery",
            type = ActivityType.BATTERY,
            title = "84%",
            subtitle = "Fast charge · 33.2W · 34.5°C",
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
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    } else true
    val btConnect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    } else true
    return PermissionStatus(overlay, notifListener, battery, postNotif, btConnect)
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
    val component = ComponentName(context, IslandNotificationListener::class.java).flattenToString()
    return enabled.contains(component, ignoreCase = true)
}

private fun openOverlaySettings(context: Context) {
    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun openNotificationListenerSettings(context: Context) {
    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

@SuppressLint("BatteryLife")
private fun openBatteryOptimizationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
}
