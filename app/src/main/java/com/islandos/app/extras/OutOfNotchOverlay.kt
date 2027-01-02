package com.islandos.app.extras

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandos.app.model.ActivityType
import com.islandos.app.model.IslandActivity
import com.islandos.app.model.IslandState
import com.islandos.app.model.TelemetrySnapshot
import com.islandos.app.ui.components.formatActivityTime
import com.islandos.app.ui.components.iconForActivity
import com.islandos.app.ui.components.rememberNowMs
import com.islandos.app.ui.theme.IslandTokens

/**
 * Ultra-thin 2px edge progress bar rendered across the top screen edge for downloads,
 * timers, or active media playback.
 */
@Composable
fun TopEdgeProgressBar(
    state: IslandState,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return
    val active = when (state) {
        is IslandState.Compact -> state.activity
        is IslandState.Split -> state.primary
        is IslandState.Expanded -> state.activity
        IslandState.Idle -> null
    } ?: return

    val progress = active.clampedProgress ?: return
    val color = IslandTokens.accentFor(active)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(Color.White.copy(alpha = 0.08f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(2.dp)
                .background(color),
        )
    }
}

/**
 * Subtle animated top-edge lighting glow for incoming calls, charging, UPI flashes,
 * or priority thermal alerts.
 */
@Composable
fun EdgeLightingGlow(
    state: IslandState,
    enabled: Boolean,
    dimFactor: Float,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return
    val active = when (state) {
        is IslandState.Compact -> state.activity
        is IslandState.Split -> state.primary
        is IslandState.Expanded -> state.activity
        IslandState.Idle -> null
    } ?: return

    val shouldGlow = active.type == ActivityType.CALL ||
        active.type == ActivityType.BATTERY ||
        active.type == ActivityType.UPI ||
        active.type == ActivityType.THERMAL ||
        active.type == ActivityType.OTP
    if (!shouldGlow) return

    val accent = IslandTokens.accentFor(active)
    val transition = rememberInfiniteTransition(label = "edge_glow")
    val alpha by transition.animateFloat(
        initialValue = 0.18f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "edge_glow_alpha",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        accent.copy(alpha = alpha * dimFactor),
                        accent.copy(alpha = alpha * dimFactor),
                        Color.Transparent,
                    )
                )
            ),
    )
}

/**
 * Inline status-bar micro-telemetry chip showing speed / temperature / hotspot clients.
 */
@Composable
fun MicroTelemetryChip(
    telemetry: TelemetrySnapshot,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return
    val parts = buildList {
        if (telemetry.downloadBytesPerSec >= 32 * 1024L) {
            add("↓${TelemetryMonitor.formatSpeed(telemetry.downloadBytesPerSec)}")
        }
        if (telemetry.isCharging && telemetry.batteryWatts >= 1f) {
            add("%.0fW".format(telemetry.batteryWatts))
        }
        if (telemetry.batteryTempCelsius >= 35f) {
            add("%.0f°".format(telemetry.batteryTempCelsius))
        }
        if (telemetry.hotspotClients > 0) {
            add("AP:${telemetry.hotspotClients}")
        }
    }
    if (parts.isEmpty()) return

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(IslandTokens.OledBlack.copy(alpha = 0.85f))
            .border(1.dp, IslandTokens.FrostedBorder, CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            text = parts.joinToString(" · "),
            color = IslandTokens.Lagoon,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/**
 * Detachable mini floating bubble that can be dragged anywhere on screen independently
 * of the camera cutout notch.
 */
@Composable
fun DetachableFloatingChipView(
    activity: IslandActivity,
    onTap: () -> Unit,
    onClose: () -> Unit,
    onDrag: (dx: Float, dy: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = IslandTokens.accentFor(activity)
    val nowMs by rememberNowMs(intervalMs = if (activity.type == ActivityType.TIMER || activity.type == ActivityType.CALL) 250L else 1_000L)
    val label = when (activity.type) {
        ActivityType.TIMER, ActivityType.CALL, ActivityType.RECORDING -> formatActivityTime(activity, nowMs)
        else -> activity.title.take(10)
    }

    Row(
        modifier = modifier
            .shadow(10.dp, CircleShape)
            .clip(CircleShape)
            .background(IslandTokens.OledBlack)
            .border(1.dp, accent.copy(alpha = 0.55f), CircleShape)
            .pointerInput(activity.id) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x, dragAmount.y)
                }
            }
            .clickable(onClick = onTap)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = iconForActivity(activity),
            contentDescription = activity.title,
            tint = accent,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            color = IslandTokens.InkPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close floating chip",
            tint = IslandTokens.InkTertiary,
            modifier = Modifier
                .size(14.dp)
                .clickable(onClick = onClose),
        )
    }
}
