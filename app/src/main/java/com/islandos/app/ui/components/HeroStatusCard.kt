package com.islandos.app.ui.components

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandos.app.bridge.MindSpaceBridge
import com.islandos.app.data.IslandStateRepository
import com.islandos.app.model.CalibrationSettings
import com.islandos.app.model.IslandActivity
import com.islandos.app.model.IslandState
import com.islandos.app.model.RippleTrigger
import com.islandos.app.service.IslandActionBridge
import com.islandos.app.ui.theme.IslandTokens

/**
 * Top Hero OLED Status Card featuring:
 * - Compact live interactive Dynamic Island pill preview
 * - Real-time battery %, overlay state (`ACTIVE` / `PAUSED`), `Blocked today: X`
 * - 1-tap Master Power Toggle with crisp haptic feedback
 */
@Composable
fun HeroStatusCard(
    state: IslandState,
    calibration: CalibrationSettings,
    rippleTrigger: RippleTrigger,
    serviceRunning: Boolean,
    activeCount: Int,
    overlayGranted: Boolean,
    onTogglePower: (Boolean) -> Unit,
    onOpenActivity: (IslandActivity) -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    val batterySnapshot = remember(rippleTrigger.id, state) {
        val intent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = (intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
        val pct = if (level >= 0) ((level * 100f) / scale.toFloat()).toInt().coerceIn(0, 100) else 0
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        pct to (plugged != 0)
    }

    val stateLabel = when (state) {
        is IslandState.Idle -> "Idle"
        is IslandState.Compact -> "Compact · ${state.activity.type.name}"
        is IslandState.Split -> "Split · ${state.primary.type.name} + ${state.secondary.type.name}"
        is IslandState.Expanded -> "Expanded · ${state.activity.type.name}"
    }

    val statusColor = if (serviceRunning) IslandTokens.Green else IslandTokens.Orange
    val statusText = if (serviceRunning) "ACTIVE" else "PAUSED"

    FrostedCard(
        contentPadding = 14.dp,
        borderColor = if (serviceRunning) IslandTokens.Green.copy(alpha = 0.24f) else IslandTokens.FrostedBorder,
    ) {
        // Top header row: Title + Master Power Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "DynamicIslandOS",
                    color = IslandTokens.InkPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                )
                AnimatedContent(
                    targetState = "v1.4.0 · $stateLabel · $activeCount active",
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "hero_sub",
                ) { line ->
                    Text(
                        text = line,
                        color = IslandTokens.InkSecondary,
                        fontSize = 11.sp,
                        letterSpacing = (-0.1).sp,
                        style = TextStyle(fontFeatureSettings = IslandTokens.TabularNumerals),
                    )
                }
            }

            // 1-tap Master Power Toggle
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (serviceRunning) IslandTokens.Green.copy(alpha = 0.18f) else IslandTokens.SurfaceElevated)
                    .border(
                        width = 1.dp,
                        color = if (serviceRunning) IslandTokens.Green.copy(alpha = 0.55f) else IslandTokens.FrostedBorderStrong,
                        shape = CircleShape,
                    )
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onTogglePower(!serviceRunning)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = if (serviceRunning) "Pause overlay" else "Start overlay",
                    tint = if (serviceRunning) IslandTokens.Green else IslandTokens.InkSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Compact live OLED pill preview stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (state is IslandState.Expanded) (198 + maxOf(0, calibration.expandedHeightOffsetDp)).dp else 64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0E0E12))
                .border(1.dp, IslandTokens.DividerSubtle, RoundedCornerShape(18.dp)),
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

        Spacer(modifier = Modifier.height(10.dp))

        // Live telemetry chips row: Overlay state | Battery % | Blocked today
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // ACTIVE / PAUSED status pill
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.14f))
                    .border(1.dp, statusColor.copy(alpha = 0.35f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(statusColor))
                AnimatedContent(targetState = statusText, label = "hero_state") { lbl ->
                    Text(
                        text = lbl,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                    )
                }
            }

            // Real-time Battery %
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(IslandTokens.SurfaceElevated)
                    .border(1.dp, IslandTokens.FrostedBorder, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = if (batterySnapshot.second) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    contentDescription = null,
                    tint = if (batterySnapshot.second) IslandTokens.Green else IslandTokens.InkSecondary,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = "${batterySnapshot.first}%",
                    color = IslandTokens.InkPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = IslandTokens.TabularNumerals),
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Blocked today badge
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(IslandTokens.Red.copy(alpha = 0.14f))
                    .border(1.dp, IslandTokens.Red.copy(alpha = 0.30f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = IslandTokens.Red, modifier = Modifier.size(12.dp))
                AnimatedContent(
                    targetState = "Blocked today: ${calibration.blockedTodayCount}",
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "hero_blocked",
                ) { txt ->
                    Text(
                        text = txt,
                        color = IslandTokens.Red,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = IslandTokens.TabularNumerals),
                    )
                }
            }
        }

        if (!overlayGranted) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Tap Power after granting Display Over Other Apps to launch the system overlay.",
                color = IslandTokens.Orange,
                fontSize = 11.sp,
            )
        }
    }
}
