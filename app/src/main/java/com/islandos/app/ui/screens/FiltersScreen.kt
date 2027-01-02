package com.islandos.app.ui.screens

import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandos.app.data.CalibrationStore
import com.islandos.app.data.IslandStateRepository
import com.islandos.app.intelligence.FilterManager
import com.islandos.app.intelligence.ManagedAppInfo
import com.islandos.app.model.CalibrationSettings
import com.islandos.app.model.FilterMode
import com.islandos.app.model.SmartCategory
import com.islandos.app.ui.components.DashboardSearchBar
import com.islandos.app.ui.components.EventDivider
import com.islandos.app.ui.components.EventToggleRow
import com.islandos.app.ui.components.FilterChipsRow
import com.islandos.app.ui.components.FrostedCard
import com.islandos.app.ui.components.HapticSwitchRow
import com.islandos.app.ui.theme.IslandTokens
import kotlinx.coroutines.launch

private enum class FiltersTab(val label: String, val icon: ImageVector) {
    APPS("Apps", Icons.Rounded.Apps),
    KEYWORDS("Keywords", Icons.Rounded.TextFields),
    CATEGORIES("Categories", Icons.Rounded.Category),
    SCHEDULE("DND & Hide", Icons.Rounded.Bedtime),
}

private enum class AppListFilter(val label: String) {
    ALL("All Apps"),
    ALLOWED("Allowed"),
    BLOCKED("Blocked"),
    MUTED("Muted"),
}

/**
 * Full-screen OLED **Filters & Rules** hub for granular notification control:
 * 1. Per-App Manager (Blacklist / Whitelist / Off, cached icons, Pin Priority, Mute 1h)
 * 2. Custom Keyword Filter Rules (Block & Always-Allow chips wired live into `NoiseShield`)
 * 3. Smart Category Toggles (all 9 live event categories)
 * 4. Quiet / DND Schedule (`HH:MM` pickers) + Auto-Hide Rules
 */
@Composable
fun FiltersScreen(
    calibrationStore: CalibrationStore,
    calibration: CalibrationSettings,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val mutedMap by IslandStateRepository.mutedPackages.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(FiltersTab.APPS) }
    var installedApps by remember { mutableStateOf<List<ManagedAppInfo>>(emptyList()) }
    var isLoadingApps by remember { mutableStateOf(true) }
    var appQuery by remember { mutableStateOf("") }
    var appFilterTab by remember { mutableStateOf(AppListFilter.ALL) }

    LaunchedEffect(Unit) {
        isLoadingApps = true
        installedApps = FilterManager.loadInstalledApps(context)
        isLoadingApps = false
    }

    val displayedApps = remember(installedApps, appQuery, appFilterTab, calibration.appFilterMode, calibration.filteredPackages, mutedMap) {
        val now = System.currentTimeMillis()
        installedApps.filter { app ->
            val matchesQuery = appQuery.isBlank() ||
                app.label.contains(appQuery, ignoreCase = true) ||
                app.packageName.contains(appQuery, ignoreCase = true)
            if (!matchesQuery) return@filter false

            val isMuted = (mutedMap[app.packageName] ?: 0L) > now
            val isBlocked = FilterManager.isPackageBlockedByRule(app.packageName, calibration)

            when (appFilterTab) {
                AppListFilter.ALL -> true
                AppListFilter.ALLOWED -> !isBlocked && !isMuted
                AppListFilter.BLOCKED -> isBlocked
                AppListFilter.MUTED -> isMuted
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IslandTokens.OledBlack)
            .safeDrawingPadding(),
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(IslandTokens.SurfaceCard)
                    .border(1.dp, IslandTokens.FrostedBorder, CircleShape)
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBack()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = IslandTokens.InkPrimary,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Filters & Rules",
                    color = IslandTokens.InkPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                )
                Text(
                    text = "Mode: ${modeDisplayLabel(calibration.appFilterMode)} · ${calibration.blockedKeywords.size} blocked kw",
                    color = IslandTokens.InkSecondary,
                    fontSize = 11.sp,
                    style = TextStyle(fontFeatureSettings = IslandTokens.TabularNumerals),
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(IslandTokens.Red.copy(alpha = 0.14f))
                    .border(1.dp, IslandTokens.Red.copy(alpha = 0.30f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "Blocked: ${calibration.blockedTodayCount}",
                    color = IslandTokens.Red,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = IslandTokens.TabularNumerals),
                )
            }
        }

        // Top Segmented Tab Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FiltersTab.entries.forEach { tab ->
                val selected = tab == activeTab
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) IslandTokens.Lagoon.copy(alpha = 0.20f) else IslandTokens.SurfaceCard)
                        .border(
                            1.dp,
                            if (selected) IslandTokens.Lagoon.copy(alpha = 0.65f) else IslandTokens.FrostedBorder,
                            CircleShape,
                        )
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activeTab = tab
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = if (selected) IslandTokens.Lagoon else IslandTokens.InkSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = tab.label,
                        color = if (selected) IslandTokens.Lagoon else IslandTokens.InkSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        AnimatedContent(
            targetState = activeTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.weight(1f),
            label = "filters_tab",
        ) { tab ->
            when (tab) {
                FiltersTab.APPS -> AppsManagerTab(
                    calibration = calibration,
                    apps = displayedApps,
                    isLoading = isLoadingApps,
                    query = appQuery,
                    onQueryChange = { appQuery = it },
                    filterTab = appFilterTab,
                    onFilterTabChange = { appFilterTab = it },
                    mutedMap = mutedMap,
                    onModeChange = { mode -> scope.launch { calibrationStore.setAppFilterMode(mode) } },
                    onTogglePackage = { pkg -> scope.launch { calibrationStore.toggleFilteredPackage(pkg) } },
                    onTogglePin = { pkg -> scope.launch { calibrationStore.togglePinnedPriorityPackage(pkg) } },
                    onToggleMute = { pkg, currentlyMuted ->
                        if (currentlyMuted) IslandStateRepository.unmutePackage(pkg)
                        else IslandStateRepository.mutePackage(pkg)
                    },
                )

                FiltersTab.KEYWORDS -> KeywordsRulesTab(
                    blockedKeywords = calibration.blockedKeywords,
                    allowedKeywords = calibration.allowedKeywords,
                    onAddBlocked = { scope.launch { calibrationStore.addBlockedKeyword(it) } },
                    onRemoveBlocked = { scope.launch { calibrationStore.removeBlockedKeyword(it) } },
                    onAddAllowed = { scope.launch { calibrationStore.addAllowedKeyword(it) } },
                    onRemoveAllowed = { scope.launch { calibrationStore.removeAllowedKeyword(it) } },
                )

                FiltersTab.CATEGORIES -> SmartCategoriesTab(
                    calibration = calibration,
                    onToggleCategory = { cat, enabled ->
                        scope.launch { calibrationStore.setCategoryEnabled(cat, enabled) }
                    },
                )

                FiltersTab.SCHEDULE -> QuietScheduleAndAutoHideTab(
                    calibration = calibration,
                    onToggleQuietMode = { scope.launch { calibrationStore.setSleepModeEnabled(it) } },
                    onPickStartTime = {
                        showDarkTimePicker(context, calibration.sleepStartHour, calibration.sleepStartMinute) { h, m ->
                            scope.launch { calibrationStore.setSleepStartTime(h, m) }
                        }
                    },
                    onPickEndTime = {
                        showDarkTimePicker(context, calibration.sleepEndHour, calibration.sleepEndMinute) { h, m ->
                            scope.launch { calibrationStore.setSleepEndTime(h, m) }
                        }
                    },
                    onToggleLandscape = { scope.launch { calibrationStore.setFullscreenAutoHide(it) } },
                    onToggleCamera = { scope.launch { calibrationStore.setAutoHideCameraApp(it) } },
                    onToggleLockscreen = { scope.launch { calibrationStore.setAutoHideLockscreen(it) } },
                    onToggleAod = { scope.launch { calibrationStore.setAutoHideAod(it) } },
                )
            }
        }
    }
}

@Composable
private fun AppsManagerTab(
    calibration: CalibrationSettings,
    apps: List<ManagedAppInfo>,
    isLoading: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    filterTab: AppListFilter,
    onFilterTabChange: (AppListFilter) -> Unit,
    mutedMap: Map<String, Long>,
    onModeChange: (FilterMode) -> Unit,
    onTogglePackage: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleMute: (String, Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            FrostedCard(contentPadding = 12.dp) {
                Text(
                    text = "Filter Mode",
                    color = IslandTokens.InkPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        FilterMode.BLACKLIST to "Blacklist Mode",
                        FilterMode.WHITELIST to "Whitelist Mode",
                        FilterMode.OFF to "Off",
                    ).forEach { (mode, label) ->
                        val selected = calibration.appFilterMode == mode
                        Box(
                            modifier = Modifier
                                .weight(if (mode == FilterMode.OFF) 0.65f else 1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) IslandTokens.Lagoon.copy(alpha = 0.20f) else IslandTokens.SurfaceElevated)
                                .border(
                                    1.dp,
                                    if (selected) IslandTokens.Lagoon.copy(alpha = 0.65f) else IslandTokens.FrostedBorder,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onModeChange(mode)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (selected) IslandTokens.Lagoon else IslandTokens.InkSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = when (calibration.appFilterMode) {
                        FilterMode.BLACKLIST -> "Allow all apps except selected (${calibration.filteredPackages.size} blocked)"
                        FilterMode.WHITELIST -> "Allow ONLY selected apps (${calibration.filteredPackages.size} allowed)"
                        FilterMode.OFF -> "Per-app rules paused (Mute 1h still applies)"
                    },
                    color = IslandTokens.InkSecondary,
                    fontSize = 11.sp,
                    style = TextStyle(fontFeatureSettings = IslandTokens.TabularNumerals),
                )
            }
        }

        item {
            DashboardSearchBar(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = "Search installed apps…",
            )
        }

        item {
            FilterChipsRow(
                categories = AppListFilter.entries.map { it.label },
                selectedCategory = filterTab.label,
                onSelect = { label ->
                    AppListFilter.entries.firstOrNull { it.label == label }?.let(onFilterTabChange)
                },
            )
        }

        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 42.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = IslandTokens.Lagoon,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        } else if (apps.isEmpty()) {
            item {
                FrostedCard(contentPadding = 22.dp) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No apps match this filter.",
                            color = IslandTokens.InkSecondary,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        } else {
            items(apps, key = { it.packageName }) { app ->
                val isSelected = calibration.filteredPackages.contains(app.packageName)
                val isPinned = calibration.pinnedPriorityPackages.contains(app.packageName)
                val isMuted = (mutedMap[app.packageName] ?: 0L) > System.currentTimeMillis()
                val muteMinutes = if (isMuted) IslandStateRepository.remainingMuteMinutes(app.packageName) else 0
                val isAllowed = when (calibration.appFilterMode) {
                    FilterMode.OFF -> true
                    FilterMode.BLACKLIST -> !isSelected
                    FilterMode.WHITELIST -> isSelected
                }

                AppRuleRow(
                    app = app,
                    isAllowed = isAllowed,
                    isPinned = isPinned,
                    isMuted = isMuted,
                    muteMinutes = muteMinutes,
                    filterMode = calibration.appFilterMode,
                    onToggleRule = { onTogglePackage(app.packageName) },
                    onTogglePin = { onTogglePin(app.packageName) },
                    onToggleMute = { onToggleMute(app.packageName, isMuted) },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }
}

@Composable
private fun AppRuleRow(
    app: ManagedAppInfo,
    isAllowed: Boolean,
    isPinned: Boolean,
    isMuted: Boolean,
    muteMinutes: Int,
    filterMode: FilterMode,
    onToggleRule: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    FrostedCard(contentPadding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Real app icon (cached async ImageBitmap)
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(IslandTokens.SurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                if (app.icon != null) {
                    Image(
                        bitmap = app.icon,
                        contentDescription = app.label,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(11.dp)),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Android,
                        contentDescription = null,
                        tint = IslandTokens.InkSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = app.label,
                        color = IslandTokens.InkPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isPinned) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(IslandTokens.Orange.copy(alpha = 0.18f))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text("PIN", color = IslandTokens.Orange, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (isMuted) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(IslandTokens.Red.copy(alpha = 0.18f))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text(
                                "${muteMinutes}m",
                                color = IslandTokens.Red,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = IslandTokens.TabularNumerals),
                            )
                        }
                    }
                }
                Text(
                    text = app.packageName,
                    color = IslandTokens.InkTertiary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Pin Priority button
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (isPinned) IslandTokens.Orange.copy(alpha = 0.20f) else IslandTokens.SurfaceElevated)
                    .border(
                        1.dp,
                        if (isPinned) IslandTokens.Orange.copy(alpha = 0.55f) else IslandTokens.FrostedBorder,
                        CircleShape,
                    )
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePin()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = if (isPinned) "Unpin priority" else "Pin priority",
                    tint = if (isPinned) IslandTokens.Orange else IslandTokens.InkTertiary,
                    modifier = Modifier.size(15.dp),
                )
            }

            // Temporary Mute 1h / Unmute button
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (isMuted) IslandTokens.Red.copy(alpha = 0.20f) else IslandTokens.SurfaceElevated)
                    .border(
                        1.dp,
                        if (isMuted) IslandTokens.Red.copy(alpha = 0.55f) else IslandTokens.FrostedBorder,
                        CircleShape,
                    )
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleMute()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = if (isMuted) "Unmute app" else "Mute 1h",
                    tint = if (isMuted) IslandTokens.Red else IslandTokens.InkTertiary,
                    modifier = Modifier.size(15.dp),
                )
            }

            // Allow / Block button
            if (filterMode != FilterMode.OFF) {
                val badgeAccent = if (isAllowed) IslandTokens.Green else IslandTokens.Red
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(badgeAccent.copy(alpha = 0.18f))
                        .border(1.dp, badgeAccent.copy(alpha = 0.50f), CircleShape)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleRule()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isAllowed) Icons.Rounded.Check else Icons.Rounded.Block,
                        contentDescription = if (isAllowed) "Allowed" else "Blocked",
                        tint = badgeAccent,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun KeywordsRulesTab(
    blockedKeywords: Set<String>,
    allowedKeywords: Set<String>,
    onAddBlocked: (String) -> Unit,
    onRemoveBlocked: (String) -> Unit,
    onAddAllowed: (String) -> Unit,
    onRemoveAllowed: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            KeywordEditorCard(
                title = "Block Keywords",
                subtitle = "Any notification containing these words is blocked immediately and counted in Blocked today.",
                accent = IslandTokens.Red,
                keywords = blockedKeywords,
                suggestions = listOf("offer", "sale", "promo", "cashback", "discount", "coupon"),
                placeholder = "Add word (e.g. promo)…",
                onAdd = onAddBlocked,
                onRemove = onRemoveBlocked,
            )
        }
        item {
            KeywordEditorCard(
                title = "Always-Allow Keywords",
                subtitle = "Overrides spam scoring & block keywords so urgent alerts always break through.",
                accent = IslandTokens.Green,
                keywords = allowedKeywords,
                suggestions = listOf("otp", "urgent", "meeting", "flight", "pnr", "emergency"),
                placeholder = "Add word (e.g. urgent)…",
                onAdd = onAddAllowed,
                onRemove = onRemoveAllowed,
            )
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun KeywordEditorCard(
    title: String,
    subtitle: String,
    accent: Color,
    keywords: Set<String>,
    suggestions: List<String>,
    placeholder: String,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var draft by remember { mutableStateOf("") }

    fun commitDraft() {
        val cleaned = FilterManager.normalizeKeyword(draft)
        if (cleaned.isNotBlank()) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onAdd(cleaned)
            draft = ""
        }
    }

    FrostedCard(contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(title, color = IslandTokens.InkPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        "${keywords.size} active",
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = IslandTokens.TabularNumerals),
                    )
                }
            }
            Text(subtitle, color = IslandTokens.InkSecondary, fontSize = 12.sp, lineHeight = 16.sp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(IslandTokens.SurfaceElevated)
                        .border(1.dp, IslandTokens.FrostedBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (draft.isEmpty()) {
                            Text(placeholder, color = IslandTokens.InkTertiary, fontSize = 13.sp)
                        }
                        BasicTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            singleLine = true,
                            cursorBrush = SolidColor(accent),
                            textStyle = TextStyle(color = IslandTokens.InkPrimary, fontSize = 13.sp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { commitDraft() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.20f))
                        .border(1.dp, accent.copy(alpha = 0.50f), RoundedCornerShape(12.dp))
                        .clickable { commitDraft() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, "Add keyword", tint = accent, modifier = Modifier.size(20.dp))
                }
            }

            if (keywords.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    keywords.sorted().forEach { kw ->
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.16f))
                                .border(1.dp, accent.copy(alpha = 0.45f), CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRemove(kw)
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(kw, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Icon(Icons.Rounded.Close, "Remove $kw", tint = accent, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }

            val remainingSuggestions = suggestions.filterNot { keywords.contains(it) }
            if (remainingSuggestions.isNotEmpty()) {
                Text("Quick add:", color = IslandTokens.InkTertiary, fontSize = 11.sp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    remainingSuggestions.forEach { sug ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(IslandTokens.SurfaceElevated)
                                .border(1.dp, IslandTokens.FrostedBorder, CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onAdd(sug)
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text("+ $sug", color = IslandTokens.InkSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartCategoriesTab(
    calibration: CalibrationSettings,
    onToggleCategory: (SmartCategory, Boolean) -> Unit,
) {
    val entries = listOf(
        Triple(SmartCategory.CALLS, Icons.Rounded.Call, IslandTokens.CallGreen),
        Triple(SmartCategory.MEDIA, Icons.Rounded.MusicNote, IslandTokens.Pink),
        Triple(SmartCategory.TIMERS_ALARMS, Icons.Rounded.Timer, IslandTokens.Orange),
        Triple(SmartCategory.CHAT_MESSAGES, Icons.Rounded.Forum, IslandTokens.Sky),
        Triple(SmartCategory.UPI_BANK, Icons.Rounded.CurrencyRupee, Color(0xFF10B981)),
        Triple(SmartCategory.OTPS, Icons.Rounded.Key, IslandTokens.Lagoon),
        Triple(SmartCategory.DELIVERY_RIDES, Icons.Rounded.LocalShipping, IslandTokens.Lagoon),
        Triple(SmartCategory.DOWNLOADS, Icons.Rounded.Download, IslandTokens.Blue),
        Triple(SmartCategory.SYSTEM_EVENTS, Icons.Rounded.Settings, IslandTokens.Yellow),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            FrostedCard(contentPadding = 14.dp) {
                entries.forEachIndexed { index, (cat, icon, accent) ->
                    EventToggleRow(
                        icon = icon,
                        accent = accent,
                        title = cat.label,
                        subtitle = cat.subtitle,
                        checked = FilterManager.isCategoryEnabled(cat, calibration),
                        onCheckedChange = { onToggleCategory(cat, it) },
                    )
                    if (index != entries.lastIndex) {
                        EventDivider()
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun QuietScheduleAndAutoHideTab(
    calibration: CalibrationSettings,
    onToggleQuietMode: (Boolean) -> Unit,
    onPickStartTime: () -> Unit,
    onPickEndTime: () -> Unit,
    onToggleLandscape: (Boolean) -> Unit,
    onToggleCamera: (Boolean) -> Unit,
    onToggleLockscreen: (Boolean) -> Unit,
    onToggleAod: (Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val isActiveNow = FilterManager.isInQuietHours(calibration)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            FrostedCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(IslandTokens.Purple.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Bedtime, null, tint = IslandTokens.Purple, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Quiet / DND Schedule", color = IslandTokens.InkPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (isActiveNow) "Active now · Only Calls & Alarms expand"
                            else "Auto-dim & quiet expand during night hours",
                            color = if (isActiveNow) IslandTokens.Purple else IslandTokens.InkSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                HapticSwitchRow(
                    title = "Enable Quiet Hours",
                    subtitle = "Blocks auto-expand, allows Calls & Alarms",
                    checked = calibration.sleepModeEnabled,
                    accent = IslandTokens.Purple,
                    onCheckedChange = onToggleQuietMode,
                )
                if (calibration.sleepModeEnabled) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TimePickerPill(
                            label = "START",
                            timeText = FilterManager.formatTime(calibration.sleepStartHour, calibration.sleepStartMinute),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPickStartTime()
                            },
                        )
                        TimePickerPill(
                            label = "END",
                            timeText = FilterManager.formatTime(calibration.sleepEndHour, calibration.sleepEndMinute),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPickEndTime()
                            },
                        )
                    }
                }
            }
        }

        item {
            FrostedCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(IslandTokens.Sky.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.VisibilityOff, null, tint = IslandTokens.Sky, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Hide Rules", color = IslandTokens.InkPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("Automatically conceal the Dynamic Island overlay", color = IslandTokens.InkSecondary, fontSize = 12.sp)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                HapticSwitchRow(
                    title = "Landscape / Games",
                    subtitle = "Hide during fullscreen videos & horizontal games",
                    checked = calibration.fullscreenAutoHide,
                    accent = IslandTokens.Sky,
                    onCheckedChange = onToggleLandscape,
                )
                EventDivider()
                HapticSwitchRow(
                    title = "Camera App",
                    subtitle = "Hide automatically whenever camera sensor is active",
                    checked = calibration.autoHideCameraApp,
                    accent = IslandTokens.Sky,
                    onCheckedChange = onToggleCamera,
                )
                EventDivider()
                HapticSwitchRow(
                    title = "Lockscreen",
                    subtitle = "Hide pill while device keyguard is locked",
                    checked = calibration.autoHideLockscreen,
                    accent = IslandTokens.Sky,
                    onCheckedChange = onToggleLockscreen,
                )
                EventDivider()
                HapticSwitchRow(
                    title = "Always-On Display",
                    subtitle = "Hide pill when screen is off / ambient AOD",
                    checked = calibration.autoHideAod,
                    accent = IslandTokens.Sky,
                    onCheckedChange = onToggleAod,
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun TimePickerPill(
    label: String,
    timeText: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(IslandTokens.SurfaceElevated)
            .border(1.dp, IslandTokens.FrostedBorderStrong, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Rounded.Schedule, null, tint = IslandTokens.Purple, modifier = Modifier.size(12.dp))
            Text(label, color = IslandTokens.InkTertiary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
        }
        Text(
            text = timeText,
            color = IslandTokens.InkPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = IslandTokens.TabularNumerals, letterSpacing = (-0.5).sp),
        )
    }
}

private fun modeDisplayLabel(mode: FilterMode): String = when (mode) {
    FilterMode.BLACKLIST -> "Blacklist"
    FilterMode.WHITELIST -> "Whitelist"
    FilterMode.OFF -> "Off"
}

private fun showDarkTimePicker(
    context: android.content.Context,
    initialHour: Int,
    initialMinute: Int,
    onPicked: (Int, Int) -> Unit,
) {
    runCatching {
        TimePickerDialog(
            context,
            android.R.style.Theme_DeviceDefault_Dialog_Alert,
            { _, hour, minute -> onPicked(hour, minute) },
            initialHour.coerceIn(0, 23),
            initialMinute.coerceIn(0, 59),
            true,
        ).show()
    }
}
