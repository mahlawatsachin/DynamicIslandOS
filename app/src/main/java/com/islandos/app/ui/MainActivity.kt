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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.islandos.app.intelligence.FilterManager
import com.islandos.app.model.CalibrationSettings
import com.islandos.app.model.ExpandAccentMode
import com.islandos.app.model.IdleCutoutShortcut
import com.islandos.app.model.PillTapAction
import com.islandos.app.model.RippleKind
import com.islandos.app.model.RippleStyle
import com.islandos.app.service.IslandActionBridge
import com.islandos.app.service.IslandNotificationListener
import com.islandos.app.service.IslandOverlayService
import com.islandos.app.ui.components.CardDivider
import com.islandos.app.ui.components.CollapsibleAccordionCard
import com.islandos.app.ui.components.DashboardSearchBar
import com.islandos.app.ui.components.EventDivider
import com.islandos.app.ui.components.EventToggleRow
import com.islandos.app.ui.components.FilterChipsRow
import com.islandos.app.ui.components.FrostedCard
import com.islandos.app.ui.components.HapticOptionSelectorRow
import com.islandos.app.ui.components.HapticScrollableOptionRow
import com.islandos.app.ui.components.HapticSliderRow
import com.islandos.app.ui.components.HapticSwitchRow
import com.islandos.app.ui.components.HapticTriggerButton
import com.islandos.app.ui.components.HeroStatusCard
import com.islandos.app.ui.components.MockTriggersCard
import com.islandos.app.ui.components.PermissionRow
import com.islandos.app.ui.components.SectionTitle
import com.islandos.app.ui.screens.FiltersScreen
import com.islandos.app.ui.theme.DynamicIslandTheme
import com.islandos.app.ui.theme.IslandTokens
import kotlinx.coroutines.launch

private val DASHBOARD_CATEGORIES = listOf(
    "All",
    "Core",
    "Intelligence",
    "Visuals",
    "Out-of-Notch",
    "MindSpace",
    "Filters",
)

private data class PermissionStatus(
    val overlayGranted: Boolean = false,
    val notificationAccessGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val postNotificationsGranted: Boolean = true,
    val bluetoothConnectGranted: Boolean = true,
)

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
                    DynamicIslandRoot(calibrationStore = calibrationStore)
                }
            }
        }
    }
}

@Composable
private fun DynamicIslandRoot(calibrationStore: CalibrationStore) {
    val calibration by calibrationStore.settings.collectAsStateWithLifecycle(
        initialValue = CalibrationSettings.DEFAULT
    )
    var showFiltersScreen by remember { mutableStateOf(false) }

    BackHandler(enabled = showFiltersScreen) {
        showFiltersScreen = false
    }

    AnimatedContent(
        targetState = showFiltersScreen,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "root_nav",
    ) { inFilters ->
        if (inFilters) {
            FiltersScreen(
                calibrationStore = calibrationStore,
                calibration = calibration,
                onBack = { showFiltersScreen = false },
            )
        } else {
            DashboardScreen(
                calibrationStore = calibrationStore,
                calibration = calibration,
                onOpenFilters = { showFiltersScreen = true },
            )
        }
    }
}

@Composable
private fun DashboardScreen(
    calibrationStore: CalibrationStore,
    calibration: CalibrationSettings,
    onOpenFilters: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current

    val islandState by IslandStateRepository.state.collectAsStateWithLifecycle()
    val rippleTrigger by IslandStateRepository.rippleTrigger.collectAsStateWithLifecycle()
    val activeActivities by IslandStateRepository.activeActivities.collectAsStateWithLifecycle()
    val serviceRunning by IslandOverlayService.isRunning.collectAsStateWithLifecycle()
    val listenerConnected by IslandNotificationListener.isConnected.collectAsStateWithLifecycle()

    var lastCrashLog by remember { mutableStateOf(DynamicIslandApp.readLastCrashLog(context)) }
    var permissions by remember { mutableStateOf(readPermissions(context)) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    // Collapsible accordion states
    var expandPermissions by remember { mutableStateOf(!permissions.overlayGranted || !permissions.notificationAccessGranted) }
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

    val q = searchQuery.trim()
    val isSearching = q.isNotEmpty()
    fun matches(vararg terms: String): Boolean =
        !isSearching || terms.any { it.contains(q, ignoreCase = true) }

    fun showCategory(cat: String): Boolean =
        isSearching || selectedCategory == "All" || selectedCategory == cat

    val grantedCount = listOf(
        permissions.overlayGranted,
        permissions.notificationAccessGranted,
        permissions.batteryUnrestricted,
    ).count { it }

    val quietWindowLabel = "${FilterManager.formatTime(calibration.sleepStartHour, calibration.sleepStartMinute)}–${FilterManager.formatTime(calibration.sleepEndHour, calibration.sleepEndMinute)}"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(IslandTokens.OledBlack)
            .safeDrawingPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Top Hero OLED Status Card
        item {
            HeroStatusCard(
                state = islandState,
                calibration = calibration,
                rippleTrigger = rippleTrigger,
                serviceRunning = serviceRunning,
                activeCount = activeActivities.size,
                overlayGranted = permissions.overlayGranted,
                onTogglePower = { enable ->
                    if (enable) {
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
                onOpenActivity = { IslandActionBridge.onOpenSourceApp(context, it) },
            )
        }

        // Crash log banner if any previous crash occurred
        lastCrashLog?.let { logText ->
            item {
                FrostedCard(contentPadding = 14.dp, borderColor = IslandTokens.Red.copy(alpha = 0.35f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Last Crash Log", color = IslandTokens.Red, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(logText.take(1_200), color = IslandTokens.InkSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 10, overflow = TextOverflow.Ellipsis)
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

        // 2. Pill Search Bar
        item {
            DashboardSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
            )
        }

        // 3. Category Filter Chips
        item {
            FilterChipsRow(
                categories = DASHBOARD_CATEGORIES,
                selectedCategory = selectedCategory,
                onSelect = { cat ->
                    if (cat == "Filters") {
                        onOpenFilters()
                    } else {
                        selectedCategory = cat
                    }
                },
            )
        }

        // Quick launch card for Granular Filters & Rules
        if (showCategory("Intelligence") && matches("filters", "rules", "apps", "whitelist", "blacklist", "keywords", "categories", "dnd", "quiet", "auto-hide")) {
            item {
                FrostedCard(
                    modifier = Modifier.clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenFilters()
                    },
                    contentPadding = 14.dp,
                    borderColor = IslandTokens.Lagoon.copy(alpha = 0.25f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(IslandTokens.Lagoon.copy(alpha = 0.16f))
                                .border(1.dp, IslandTokens.Lagoon.copy(alpha = 0.35f), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.FilterList, null, tint = IslandTokens.Lagoon, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("Filters & Rules", color = IslandTokens.InkPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Per-app manager, keywords, 9 categories & DND ($quietWindowLabel)",
                                color = IslandTokens.InkSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, "Open Filters & Rules", tint = IslandTokens.Lagoon)
                    }
                }
            }
        }

        // Permissions (Core)
        if (showCategory("Core") && matches("permissions", "overlay", "notification", "battery", "bluetooth", "originos")) {
            item {
                CollapsibleAccordionCard(
                    title = "Permissions",
                    subtitle = "$grantedCount/3 core granted · ${if (listenerConnected) "Listener live" else "Check access"}",
                    icon = Icons.Rounded.Security,
                    accent = if (grantedCount == 3) IslandTokens.Green else IslandTokens.Orange,
                    badgeText = "$grantedCount/3",
                    expanded = expandPermissions || isSearching,
                    onToggle = { expandPermissions = !expandPermissions },
                ) {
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
        }

        // Intelligence Engine
        if (showCategory("Intelligence") && matches("intelligence", "noise shield", "spam", "upi", "bank", "smart actions", "meeting", "pnr", "grouping", "thermal", "commute", "ride", "sleep", "night", "dnd")) {
            item {
                CollapsibleAccordionCard(
                    title = "Intelligence Engine",
                    subtitle = "Shield ${if (calibration.noiseShieldEnabled) "ON" else "OFF"} · Quiet $quietWindowLabel",
                    icon = Icons.Rounded.Psychology,
                    accent = IslandTokens.Lagoon,
                    badgeText = "${calibration.blockedTodayCount}",
                    expanded = expandIntelligence || isSearching,
                    onToggle = { expandIntelligence = !expandIntelligence },
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Blocked today: ${calibration.blockedTodayCount} · ${calibration.blockedKeywords.size} custom rules",
                            color = IslandTokens.Red,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        TextButton(onClick = { scope.launch { calibrationStore.resetBlockedToday() } }) {
                            Text("Reset", color = IslandTokens.InkSecondary, fontSize = 12.sp)
                        }
                    }
                    EventDivider()
                    HapticSwitchRow("Noise Shield", "Scores & blocks spam/marketing promos", calibration.noiseShieldEnabled) { scope.launch { calibrationStore.setNoiseShieldEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("UPI / Bank Flash", "INR credit/debit pill (₹+500 / ₹-240)", calibration.upiFlashEnabled) { scope.launch { calibrationStore.setUpiFlashEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Smart Actions", "Meeting Join, PNR/Tracking & Quick Replies", calibration.smartActionsEnabled) { scope.launch { calibrationStore.setSmartActionsEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Message Grouping", "Group rapid chats (+N badge) & Mute 1h", calibration.messageGroupingEnabled) { scope.launch { calibrationStore.setMessageGroupingEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Thermal Alert (≥ 42°C)", "Throttled warning (10-min cooldown)", calibration.thermalAlertEnabled) { scope.launch { calibrationStore.setThermalAlertEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Commute / Ride Lock", "Pin Maps, Uber, Rapido & Ola on top", calibration.commuteLockEnabled) { scope.launch { calibrationStore.setCommuteLockEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Sleep / Night Intelligence", "Quiet hours ($quietWindowLabel) · edit in Filters", calibration.sleepModeEnabled) { scope.launch { calibrationStore.setSleepModeEnabled(it) } }
                }
            }
        }

        // Visual Effects & Ripples
        if (showCategory("Visuals") && matches("ripple", "visual", "effect", "burn-in", "dim", "blur", "frosted", "wave", "pulse")) {
            item {
                CollapsibleAccordionCard(
                    title = "Ripple & Visual Effects",
                    subtitle = "Style: ${calibration.rippleStyle.label} · Blur ${if (calibration.frostedBlurEnabled) "ON" else "OFF"}",
                    icon = Icons.Rounded.WaterDrop,
                    accent = IslandTokens.Sky,
                    expanded = expandEffects || isSearching,
                    onToggle = { expandEffects = !expandEffects },
                ) {
                    HapticSwitchRow("Radial Energy Ripples", "Charging, UPI, action & MindSpace waves", calibration.rippleEnabled, IslandTokens.Sky) { scope.launch { calibrationStore.setRippleEnabled(it) } }
                    Spacer(modifier = Modifier.height(6.dp))
                    HapticOptionSelectorRow("Ripple Style", RippleStyle.entries.map { it.name to it.label }, calibration.rippleStyle.name) { key ->
                        RippleStyle.entries.firstOrNull { it.name == key }?.let { style ->
                            scope.launch { calibrationStore.setRippleStyle(style) }
                            IslandStateRepository.triggerRipple(RippleKind.MINDSPACE_SAVED)
                        }
                    }
                    EventDivider()
                    HapticSwitchRow("OLED Burn-in Shift", "Moves idle pill 1–2 px every 3 min", calibration.burnInProtectionEnabled, IslandTokens.Sky) { scope.launch { calibrationStore.setBurnInProtectionEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Smart Auto-Dimming", "Softens border glow at low brightness", calibration.autoDimEnabled, IslandTokens.Sky) { scope.launch { calibrationStore.setAutoDimEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Frosted Backdrop Blur", "Android 12+ RenderEffect behind card", calibration.frostedBlurEnabled, IslandTokens.Sky) { scope.launch { calibrationStore.setFrostedBlurEnabled(it) } }
                }
            }
        }

        // Expand Bar Customization (Visuals)
        if (showCategory("Visuals") && matches("expand", "bar", "width", "radius", "opacity", "border", "accent", "dismiss", "swipe", "secondary")) {
            item {
                CollapsibleAccordionCard(
                    title = "Expand Bar Customization",
                    subtitle = "${calibration.expandedWidthDp}dp · ${calibration.expandedCornerRadiusDp}dp · ${calibration.expandAccentMode.label}",
                    icon = Icons.Rounded.Layers,
                    accent = IslandTokens.Orange,
                    expanded = expandBarStyle || isSearching,
                    onToggle = { expandBarStyle = !expandBarStyle },
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { scope.launch { calibrationStore.resetExpandBarStyle() } }) {
                            Icon(Icons.Rounded.Refresh, null, tint = IslandTokens.Lagoon, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset Style", color = IslandTokens.Lagoon, fontSize = 12.sp)
                        }
                    }
                    HapticSliderRow("Expanded Width", calibration.expandedWidthDp, 280f..390f, "dp") { scope.launch { calibrationStore.setExpandedWidthDp(it) } }
                    HapticSliderRow("Corner Radius", calibration.expandedCornerRadiusDp, 16f..36f, "dp") { scope.launch { calibrationStore.setExpandedCornerRadiusDp(it) } }
                    HapticSliderRow("Height Adjustment", calibration.expandedHeightOffsetDp, -16f..36f, "dp") { scope.launch { calibrationStore.setExpandedHeightOffsetDp(it) } }
                    HapticSliderRow("Background Opacity", calibration.expandedBgOpacityPercent, 75f..100f, "%") { scope.launch { calibrationStore.setExpandedBgOpacityPercent(it) } }
                    HapticSliderRow("Border Glow Opacity", calibration.borderOpacityPercent, 0f..40f, "%") { scope.launch { calibrationStore.setBorderOpacityPercent(it) } }
                    Spacer(modifier = Modifier.height(6.dp))
                    HapticOptionSelectorRow("Accent Style", ExpandAccentMode.entries.map { it.name to it.label }, calibration.expandAccentMode.name) { key ->
                        ExpandAccentMode.entries.firstOrNull { it.name == key }?.let { scope.launch { calibrationStore.setExpandAccentMode(it) } }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HapticOptionSelectorRow("Banner Auto-Dismiss", listOf("3" to "3s", "6" to "6s", "10" to "10s", "15" to "15s"), calibration.notificationAutoDismissSeconds.toString()) { key ->
                        key.toIntOrNull()?.let { scope.launch { calibrationStore.setNotificationAutoDismissSeconds(it) } }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HapticOptionSelectorRow("Pill Tap Action", PillTapAction.entries.map { it.name to it.label }, calibration.pillTapAction.name) { key ->
                        PillTapAction.entries.firstOrNull { it.name == key }?.let { scope.launch { calibrationStore.setPillTapAction(it) } }
                    }
                    EventDivider()
                    HapticSwitchRow("Auto-Expand Notifications", "Open banners automatically", calibration.autoExpandNotifications, IslandTokens.Orange) { scope.launch { calibrationStore.setAutoExpandNotifications(it) } }
                    EventDivider()
                    HapticSwitchRow("Swipe Up to Collapse", "Drag expanded card upward to close", calibration.swipeUpToCollapse, IslandTokens.Orange) { scope.launch { calibrationStore.setSwipeUpToCollapse(it) } }
                    EventDivider()
                    HapticSwitchRow("Show Secondary Split Chip", "Top-right badge to switch tasks", calibration.showSecondaryChip, IslandTokens.Orange) { scope.launch { calibrationStore.setShowSecondaryChip(it) } }
                }
            }
        }

        // Out-of-Notch & Pro Extras
        if (showCategory("Out-of-Notch") && matches("out-of-notch", "edge", "lighting", "chip", "detachable", "telemetry", "speed", "charging", "hotspot", "privacy", "clipboard", "palette", "swipe", "landscape", "shortcut", "backup", "json", "export", "import")) {
            item {
                CollapsibleAccordionCard(
                    title = "Out-of-Notch & Pro Extras",
                    subtitle = "Edge bar, floating chip, telemetry & backup",
                    icon = Icons.Rounded.OpenInFull,
                    accent = IslandTokens.Purple,
                    expanded = expandExtras || isSearching,
                    onToggle = { expandExtras = !expandExtras },
                ) {
                    HapticSwitchRow("Top 2px Edge Progress Bar", "Thin line for downloads, timers & media", calibration.edgeProgressBarEnabled, IslandTokens.Purple) { scope.launch { calibrationStore.setEdgeProgressBarEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Edge Lighting Glow", "Animated border glow for calls/UPI/charge", calibration.edgeLightingEnabled, IslandTokens.Purple) { scope.launch { calibrationStore.setEdgeLightingEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Detachable Floating Chip", "Pin active timer/call/speed anywhere", calibration.detachableChipEnabled, IslandTokens.Purple) { scope.launch { calibrationStore.setDetachableChipEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Status Micro-Telemetry", "Tiny speed / wattage / temp / AP chip", calibration.statusMicroTelemetryEnabled, IslandTokens.Purple) { scope.launch { calibrationStore.setStatusMicroTelemetryEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Charging Wattage & Temp", "Shows W & °C when plugged in", calibration.telemetryChargingEnabled, IslandTokens.Purple) { scope.launch { calibrationStore.setTelemetryChargingEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Live Internet Speed Pill", "Shows KB/s or MB/s during downloads", calibration.telemetrySpeedEnabled, IslandTokens.Purple) { scope.launch { calibrationStore.setTelemetrySpeedEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Hotspot Client Counter", "Includes connected devices in telemetry", calibration.telemetryHotspotEnabled, IslandTokens.Purple) { scope.launch { calibrationStore.setTelemetryHotspotEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Mic / Camera Privacy Dot", "Live privacy indicator pill", calibration.telemetryPrivacyEnabled, IslandTokens.Purple) { scope.launch { calibrationStore.setTelemetryPrivacyEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Clipboard Quick Pill", "Share / Open Link / Save on copy", calibration.clipboardPillEnabled, IslandTokens.Purple) { scope.launch { calibrationStore.setClipboardPillEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Album-Art Palette Tint", "Match Media card & EQ to cover art", calibration.paletteTintEnabled, IslandTokens.Purple) { scope.launch { calibrationStore.setPaletteTintEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Pill Horizontal Swipe", "Skip track or cycle notifications", calibration.pillSwipeEnabled, IslandTokens.Purple) { scope.launch { calibrationStore.setPillSwipeEnabled(it) } }
                    EventDivider()
                    HapticSwitchRow("Fullscreen / Landscape Hide", "Auto-hide overlay in games & video", calibration.fullscreenAutoHide, IslandTokens.Purple) { scope.launch { calibrationStore.setFullscreenAutoHide(it) } }

                    EventDivider()
                    Text("Idle Cutout Shortcuts", color = IslandTokens.InkPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    HapticScrollableOptionRow("Single Tap", IdleCutoutShortcut.entries.map { it.name to it.label }, calibration.idleSingleTap.name) { key ->
                        IdleCutoutShortcut.entries.firstOrNull { it.name == key }?.let { scope.launch { calibrationStore.setIdleSingleTap(it) } }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    HapticScrollableOptionRow("Double Tap", IdleCutoutShortcut.entries.map { it.name to it.label }, calibration.idleDoubleTap.name) { key ->
                        IdleCutoutShortcut.entries.firstOrNull { it.name == key }?.let { scope.launch { calibrationStore.setIdleDoubleTap(it) } }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    HapticScrollableOptionRow("Long Press", IdleCutoutShortcut.entries.map { it.name to it.label }, calibration.idleLongPress.name) { key ->
                        IdleCutoutShortcut.entries.firstOrNull { it.name == key }?.let { scope.launch { calibrationStore.setIdleLongPress(it) } }
                    }

                    EventDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HapticTriggerButton("Export JSON", Icons.Rounded.Download, IslandTokens.Sky, Modifier.weight(1f)) {
                            exportJsonLauncher.launch("dynamic_island_backup.json")
                        }
                        HapticTriggerButton("Import JSON", Icons.Rounded.Upload, IslandTokens.Green, Modifier.weight(1f)) {
                            importJsonLauncher.launch(arrayOf("application/json", "text/plain"))
                        }
                    }
                }
            }
        }

        // MindSpace Bridge
        if (showCategory("MindSpace") && matches("mindspace", "bridge", "folder", "brain drop", "save", "ideas")) {
            item {
                CollapsibleAccordionCard(
                    title = "MindSpace Bridge",
                    subtitle = "Default: ${calibration.mindSpaceDefaultFolder}",
                    icon = Icons.Rounded.AutoAwesome,
                    accent = IslandTokens.Lagoon,
                    expanded = expandMindSpace || isSearching,
                    onToggle = { expandMindSpace = !expandMindSpace },
                ) {
                    HapticSwitchRow("Enable MindSpace Bridge", "Routes UPI, links, meetings & notes", calibration.mindSpaceEnabled) { scope.launch { calibrationStore.setMindSpaceEnabled(it) } }
                    Spacer(modifier = Modifier.height(8.dp))
                    HapticScrollableOptionRow(
                        title = "Default Folder",
                        options = MindSpaceBridge.FOLDERS.map { it to it },
                        selectedKey = calibration.mindSpaceDefaultFolder,
                        onSelect = { folder -> scope.launch { calibrationStore.setMindSpaceDefaultFolder(folder) } },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HapticTriggerButton("Test Save", Icons.Rounded.AutoAwesome, IslandTokens.Lagoon, Modifier.weight(1f)) {
                            MindSpaceBridge.saveItem(
                                context = context,
                                title = "DynamicIslandOS Idea",
                                content = "Saved directly from DynamicIslandOS MindSpace Bridge test.",
                                targetFolder = calibration.mindSpaceDefaultFolder,
                            )
                        }
                        HapticTriggerButton("Brain Drop", Icons.Rounded.Mic, IslandTokens.Pink, Modifier.weight(1f)) {
                            MindSpaceBridge.launchQuickBrainDrop(context, calibration.mindSpaceDefaultFolder)
                        }
                    }
                }
            }
        }

        // Android System Events (Core)
        if (showCategory("Core") && matches("system", "events", "battery", "charging", "bluetooth", "ringer", "silent", "torch", "flashlight", "airplane", "otp", "navigation", "volume")) {
            item {
                CollapsibleAccordionCard(
                    title = "Android System Events",
                    subtitle = "Battery, BT, ringer, torch, OTP & nav",
                    icon = Icons.Rounded.NotificationsActive,
                    accent = IslandTokens.Green,
                    expanded = expandSystemEvents || isSearching,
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
        }

        // Cutout Calibration (Core)
        if (showCategory("Core") && matches("cutout", "calibration", "offset", "width", "height", "idle", "pill")) {
            item {
                CollapsibleAccordionCard(
                    title = "Cutout Calibration",
                    subtitle = "X:${calibration.offsetX} Y:${calibration.offsetY} · ${calibration.pillWidthDp}×${calibration.pillHeightDp}",
                    icon = Icons.Rounded.Timer,
                    accent = IslandTokens.InkSecondary,
                    expanded = expandCutout || isSearching,
                    onToggle = { expandCutout = !expandCutout },
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { scope.launch { calibrationStore.resetCalibration() } }) {
                            Icon(Icons.Rounded.Refresh, null, tint = IslandTokens.Lagoon, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset Cutout", color = IslandTokens.Lagoon, fontSize = 12.sp)
                        }
                    }
                    HapticSliderRow("X Offset", calibration.offsetX, -120f..120f, "dp") { scope.launch { calibrationStore.setOffsetX(it) } }
                    HapticSliderRow("Y Offset", calibration.offsetY, 0f..80f, "dp") { scope.launch { calibrationStore.setOffsetY(it) } }
                    HapticSliderRow("Width", calibration.pillWidthDp, 64f..220f, "dp") { scope.launch { calibrationStore.setPillWidthDp(it) } }
                    HapticSliderRow("Height", calibration.pillHeightDp, 24f..52f, "dp") { scope.launch { calibrationStore.setPillHeightDp(it) } }
                    EventDivider()
                    HapticSwitchRow("Show Idle Cutout Pill", "Hide completely when idle", calibration.showIdleCutout) { scope.launch { calibrationStore.setShowIdleCutout(it) } }
                }
            }
        }

        // Mock Test Triggers
        if (selectedCategory == "All" || selectedCategory == "Core" || isSearching) {
            item { SectionTitle(title = "Mock Test Triggers", trailing = "Long-press feedback") }
            item {
                MockTriggersCard(
                    defaultMindSpaceFolder = calibration.mindSpaceDefaultFolder,
                    searchQuery = q,
                )
            }
        }

        // Vivo OriginOS 6 Note
        if (selectedCategory == "All" || selectedCategory == "Core") {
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
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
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
