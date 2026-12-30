package com.islandos.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandos.app.model.ActivityType
import com.islandos.app.model.CalibrationSettings
import com.islandos.app.model.IslandActivity
import com.islandos.app.model.IslandState
import com.islandos.app.ui.theme.IslandTokens

/**
 * Shared spring specification matching the prompt and `islandcn` feel.
 */
private val IslandContainerSpring = spring<Dp>(
    dampingRatio = 0.78f,
    stiffness = Spring.StiffnessMediumLow,
)

object IslandDimensions {
    val ExpandedWidth: Dp = 356.dp
    val CompactDefaultWidth: Dp = 212.dp
    val SplitPrimaryWidth: Dp = 178.dp
    val SplitBubbleGap: Dp = 8.dp
    val ExpandedCornerRadius: Dp = 28.dp

    fun expandedHeightFor(type: ActivityType): Dp = when (type) {
        ActivityType.CALL -> 96.dp
        ActivityType.MEDIA -> 148.dp
        ActivityType.TIMER -> 112.dp
        ActivityType.DELIVERY -> 124.dp
        ActivityType.RECORDING -> 108.dp
        ActivityType.OTP -> 112.dp
        ActivityType.BATTERY -> 112.dp
        ActivityType.AUDIO_DEVICE -> 96.dp
        ActivityType.RINGER -> 92.dp
        ActivityType.VOLUME -> 100.dp
        ActivityType.FLASHLIGHT -> 98.dp
        ActivityType.CONNECTIVITY -> 94.dp
        ActivityType.NAVIGATION -> 116.dp
        ActivityType.ALERT -> 104.dp
    }

    fun expandedHeightFor(type: ActivityType, calibration: CalibrationSettings): Dp =
        (expandedHeightFor(type) + calibration.expandedHeightOffsetDp.dp).coerceAtLeast(80.dp)
}

/**
 * Pure Jetpack Compose implementation of the 4-state `islandcn` Dynamic Island:
 * - [IslandState.Idle]
 * - [IslandState.Compact]
 * - [IslandState.Split]
 * - [IslandState.Expanded]
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DynamicIslandComposable(
    state: IslandState,
    calibration: CalibrationSettings,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onSwipeUp: () -> Unit,
    onSecondaryTap: () -> Unit,
    onPlayPause: (IslandActivity) -> Unit,
    onSkipNext: (IslandActivity) -> Unit,
    onSkipPrev: (IslandActivity) -> Unit,
    onAnswerCall: (IslandActivity) -> Unit,
    onDeclineCall: (IslandActivity) -> Unit,
    onDismiss: (IslandActivity) -> Unit,
    onOpenActivity: (IslandActivity) -> Unit,
    modifier: Modifier = Modifier,
    onCopyOtp: (IslandActivity) -> Unit = {},
) {
    val haptics = LocalHapticFeedback.current
    val baseHeight = calibration.pillHeightDp.dp
    val idleWidth = calibration.pillWidthDp.dp

    val targetWidth = when (state) {
        is IslandState.Idle -> if (calibration.showIdleCutout) idleWidth else 0.dp
        is IslandState.Compact -> maxOf(idleWidth + 82.dp, IslandDimensions.CompactDefaultWidth)
        is IslandState.Split -> maxOf(idleWidth + 48.dp, IslandDimensions.SplitPrimaryWidth)
        is IslandState.Expanded -> calibration.expandedWidthDp.coerceIn(280, 390).dp
    }

    val targetHeight = when (state) {
        is IslandState.Idle -> if (calibration.showIdleCutout) baseHeight else 0.dp
        is IslandState.Compact -> baseHeight.coerceAtLeast(36.dp)
        is IslandState.Split -> baseHeight.coerceAtLeast(36.dp)
        is IslandState.Expanded -> IslandDimensions.expandedHeightFor(state.activity.type, calibration)
    }

    // Smoothly transition corner radius between 50% pill (height/2) and user-configured Expanded radius.
    val targetCornerRadius = when (state) {
        is IslandState.Expanded -> calibration.expandedCornerRadiusDp.coerceIn(16, 36).dp
        else -> targetHeight / 2f
    }

    val animatedWidth by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = IslandContainerSpring,
        label = "island_width",
    )
    val animatedHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = IslandContainerSpring,
        label = "island_height",
    )
    val animatedCorner by animateDpAsState(
        targetValue = targetCornerRadius,
        animationSpec = IslandContainerSpring,
        label = "island_corner",
    )
    val bubbleSize by animateDpAsState(
        targetValue = if (state is IslandState.Split) baseHeight.coerceAtLeast(36.dp) else 0.dp,
        animationSpec = IslandContainerSpring,
        label = "island_bubble_size",
    )
    val bubbleGap by animateDpAsState(
        targetValue = if (state is IslandState.Split) IslandDimensions.SplitBubbleGap else 0.dp,
        animationSpec = IslandContainerSpring,
        label = "island_bubble_gap",
    )

    val safeWidth = animatedWidth.coerceAtLeast(0.dp)
    val safeHeight = animatedHeight.coerceAtLeast(0.dp)
    val safeCorner = animatedCorner.coerceAtLeast(0.dp)
    val safeBubbleSize = bubbleSize.coerceAtLeast(0.dp)
    val safeBubbleGap = bubbleGap.coerceAtLeast(0.dp)

    val pillShape = RoundedCornerShape(safeCorner)
    val bgAlpha = if (state is IslandState.Expanded) {
        (calibration.expandedBgOpacityPercent.coerceIn(75, 100) / 100f)
    } else {
        1f
    }
    val borderAlpha = if (state is IslandState.Idle && !calibration.showIdleCutout) {
        0f
    } else {
        (calibration.borderOpacityPercent.coerceIn(0, 40) / 100f)
    }
    val borderColor = Color.White.copy(alpha = borderAlpha)
    val elevation = if (state is IslandState.Expanded) 18.dp else 4.dp

    var cumulativeDragY by remember { mutableFloatStateOf(0f) }

    Row(
        modifier = modifier.pointerInput(state, calibration.swipeUpToCollapse) {
            if (!calibration.swipeUpToCollapse) return@pointerInput
            detectVerticalDragGestures(
                onDragStart = { cumulativeDragY = 0f },
                onVerticalDrag = { _, dragAmount ->
                    cumulativeDragY += dragAmount
                    if (cumulativeDragY < -28f) {
                        cumulativeDragY = 0f
                        if (state is IslandState.Expanded) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSwipeUp()
                        }
                    }
                },
            )
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        // Primary Dynamic Island Container
        Box(
            modifier = Modifier
                .width(safeWidth)
                .height(safeHeight)
                .shadow(
                    elevation = elevation,
                    shape = pillShape,
                    ambientColor = Color.Black.copy(alpha = 0.7f),
                    spotColor = Color.Black.copy(alpha = 0.7f),
                )
                .clip(pillShape)
                .background(IslandTokens.OledBlack.copy(alpha = bgAlpha))
                .border(width = 1.dp, color = borderColor, shape = pillShape)
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = state !is IslandState.Idle,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTap()
                    },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = state,
                transitionSpec = {
                    fadeIn(tween(150)) togetherWith fadeOut(tween(100))
                },
                contentKey = { target ->
                    when (target) {
                        is IslandState.Idle -> "idle"
                        is IslandState.Compact -> "compact:${target.activity.id}:${target.activity.type}"
                        is IslandState.Split -> "split:${target.primary.id}:${target.primary.type}"
                        is IslandState.Expanded -> "expanded:${target.activity.id}:${target.activity.type}"
                    }
                },
                label = "island_content",
            ) { current ->
                when (current) {
                    is IslandState.Idle -> IdleContent(showDot = calibration.showIdleCutout)
                    is IslandState.Compact -> CompactContent(
                        activity = current.activity,
                        calibration = calibration,
                    )
                    is IslandState.Split -> CompactContent(
                        activity = current.primary,
                        calibration = calibration,
                        isSplitPrimary = true,
                    )
                    is IslandState.Expanded -> ExpandedContent(
                        activity = current.activity,
                        secondary = current.secondary,
                        calibration = calibration,
                        onPlayPause = { onPlayPause(current.activity) },
                        onSkipNext = { onSkipNext(current.activity) },
                        onSkipPrev = { onSkipPrev(current.activity) },
                        onAnswerCall = { onAnswerCall(current.activity) },
                        onDeclineCall = { onDeclineCall(current.activity) },
                        onDismiss = { onDismiss(current.activity) },
                        onOpenActivity = { onOpenActivity(current.activity) },
                        onSecondaryTap = onSecondaryTap,
                        onCopyOtp = { onCopyOtp(current.activity) },
                    )
                }
            }
        }

        // Detached secondary circular bubble for Split state (ported from islandcn)
        AnimatedVisibility(
            visible = state is IslandState.Split,
            enter = fadeIn(tween(160)) + scaleIn(
                initialScale = 0.4f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
            ),
            exit = fadeOut(tween(100)) + scaleOut(targetScale = 0.4f),
        ) {
            val secondary = (state as? IslandState.Split)?.secondary
            if (secondary != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(safeBubbleGap))
                    SecondarySplitBubble(
                        activity = secondary,
                        size = safeBubbleSize,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSecondaryTap()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun IdleContent(showDot: Boolean) {
    if (!showDot) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        // Subtle cutout indicator dot tucked toward the trailing edge.
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.16f)),
        )
    }
}

@Composable
private fun CompactContent(
    activity: IslandActivity,
    calibration: CalibrationSettings,
    isSplitPrimary: Boolean = false,
) {
    val nowMs by rememberNowMs(intervalMs = if (activity.type == ActivityType.TIMER || activity.type == ActivityType.CALL || activity.type == ActivityType.RECORDING) 250L else 1_000L)
    val accent = IslandTokens.accentFor(activity, calibration.expandAccentMode)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isSplitPrimary) 9.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Leading slot
        when (activity.type) {
            ActivityType.RECORDING -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    RecordingPulseDot(size = 8.dp)
                    if (!isSplitPrimary) {
                        Text(
                            text = "REC",
                            color = IslandTokens.Red,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                        )
                    }
                }
            }

            ActivityType.CALL -> {
                ActivityArtworkBadge(
                    activity = activity,
                    size = 22.dp,
                    cornerRadius = 11.dp,
                    iconSize = 13.dp,
                )
            }

            else -> {
                ActivityArtworkBadge(
                    activity = activity,
                    size = 22.dp,
                    cornerRadius = if (activity.type == ActivityType.MEDIA) 6.dp else 11.dp,
                    iconSize = 13.dp,
                )
            }
        }

        // Trailing slot
        when (activity.type) {
            ActivityType.MEDIA -> {
                IslandLevelMeter(
                    active = activity.isPlaying,
                    color = accent,
                    barCount = 4,
                    barWidth = 2.5.dp,
                    barGap = 2.dp,
                    height = 14.dp,
                )
            }

            ActivityType.TIMER -> {
                val progress = timerProgress(activity, nowMs)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (!isSplitPrimary) {
                        Text(
                            text = formatActivityTime(activity, nowMs),
                            color = IslandTokens.Orange,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                    IslandProgressRing(
                        progress = progress,
                        color = IslandTokens.Orange,
                        size = 18.dp,
                        strokeWidth = 2.2.dp,
                    )
                }
            }

            ActivityType.DELIVERY -> {
                val progress = activity.clampedProgress ?: 0.65f
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (!isSplitPrimary && activity.subtitle.isNotBlank()) {
                        Text(
                            text = activity.subtitle.take(8),
                            color = IslandTokens.Lagoon,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IslandProgressRing(
                        progress = progress,
                        color = IslandTokens.Lagoon,
                        size = 18.dp,
                        strokeWidth = 2.2.dp,
                    )
                }
            }

            ActivityType.CALL -> {
                if (activity.isIncomingCall) {
                    IslandLevelMeter(
                        active = true,
                        color = IslandTokens.CallGreen,
                        barCount = 3,
                        height = 13.dp,
                    )
                } else {
                    Text(
                        text = formatActivityTime(activity, nowMs),
                        color = IslandTokens.TalkGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }

            ActivityType.RECORDING -> {
                Text(
                    text = formatActivityTime(activity, nowMs),
                    color = IslandTokens.InkPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }

            ActivityType.BATTERY -> {
                val eventAccent = IslandTokens.accentFor(activity)
                val progress = activity.clampedProgress ?: 0.5f
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (!isSplitPrimary) {
                        Text(
                            text = activity.title,
                            color = eventAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    IslandProgressRing(
                        progress = progress,
                        color = eventAccent,
                        size = 18.dp,
                        strokeWidth = 2.4.dp,
                    )
                }
            }

            ActivityType.OTP -> {
                Text(
                    text = if (isSplitPrimary) "OTP" else activity.title,
                    color = IslandTokens.Lagoon,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }

            ActivityType.RINGER, ActivityType.FLASHLIGHT, ActivityType.CONNECTIVITY -> {
                val eventAccent = IslandTokens.accentFor(activity)
                val label = when (activity.type) {
                    ActivityType.FLASHLIGHT -> "ON"
                    else -> activity.title.take(10)
                }
                Text(
                    text = label,
                    color = eventAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            ActivityType.AUDIO_DEVICE -> {
                val eventAccent = IslandTokens.accentFor(activity)
                if (!isSplitPrimary) {
                    Text(
                        text = if (activity.statusTag == "disconnected") "Off" else activity.title.take(10),
                        color = eventAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(eventAccent),
                    )
                }
            }

            ActivityType.VOLUME -> {
                val eventAccent = IslandTokens.accentFor(activity)
                val progress = activity.clampedProgress ?: 0f
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (!isSplitPrimary) {
                        IslandLinearProgress(
                            progress = progress,
                            color = eventAccent,
                            height = 4.dp,
                            modifier = Modifier.width(38.dp),
                        )
                    }
                    Text(
                        text = activity.title,
                        color = eventAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }

            ActivityType.NAVIGATION -> {
                val navLabel = activity.navDistance ?: activity.navEta ?: "NAV"
                Text(
                    text = if (isSplitPrimary) navLabel.take(6) else navLabel.take(10),
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            ActivityType.ALERT -> {
                if (!isSplitPrimary) {
                    Text(
                        text = activity.title.take(10),
                        color = IslandTokens.InkPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondarySplitBubble(
    activity: IslandActivity,
    size: Dp,
    onClick: () -> Unit,
) {
    val nowMs by rememberNowMs(intervalMs = if (activity.type == ActivityType.TIMER) 350L else 1_500L)
    val accent = IslandTokens.accentFor(activity.type)

    Box(
        modifier = Modifier
            .size(size)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(IslandTokens.OledBlack)
            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when (activity.type) {
            ActivityType.TIMER, ActivityType.DELIVERY -> {
                IslandProgressRing(
                    progress = timerProgress(activity, nowMs),
                    color = accent,
                    size = (size - 8.dp).coerceAtLeast(22.dp),
                    strokeWidth = 2.2.dp,
                ) {
                    Icon(
                        imageVector = iconForActivity(activity.type),
                        contentDescription = activity.title,
                        tint = accent,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            ActivityType.MEDIA -> {
                IslandLevelMeter(
                    active = activity.isPlaying,
                    color = accent,
                    barCount = 3,
                    barWidth = 2.5.dp,
                    barGap = 2.dp,
                    height = 13.dp,
                )
            }

            ActivityType.RECORDING -> {
                RecordingPulseDot(size = 10.dp)
            }

            else -> {
                ActivityArtworkBadge(
                    activity = activity,
                    size = 24.dp,
                    cornerRadius = 12.dp,
                    iconSize = 14.dp,
                )
            }
        }
    }
}

@Composable
private fun ExpandedContent(
    activity: IslandActivity,
    secondary: IslandActivity?,
    calibration: CalibrationSettings,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrev: () -> Unit,
    onAnswerCall: () -> Unit,
    onDeclineCall: () -> Unit,
    onDismiss: () -> Unit,
    onOpenActivity: () -> Unit,
    onSecondaryTap: () -> Unit,
    onCopyOtp: () -> Unit,
) {
    val nowMs by rememberNowMs(intervalMs = if (activity.type == ActivityType.TIMER || activity.type == ActivityType.CALL || activity.type == ActivityType.RECORDING) 250L else 1_000L)
    val accentOverride = IslandTokens.accentFor(activity, calibration.expandAccentMode)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        when (activity.type) {
            ActivityType.CALL -> ExpandedCallCard(
                activity = activity,
                nowMs = nowMs,
                onAnswer = onAnswerCall,
                onDecline = onDeclineCall,
                onOpen = onOpenActivity,
            )

            ActivityType.MEDIA -> ExpandedMediaCard(
                activity = activity,
                onPlayPause = onPlayPause,
                onSkipNext = onSkipNext,
                onSkipPrev = onSkipPrev,
                onDismiss = onDismiss,
                onOpen = onOpenActivity,
            )

            ActivityType.TIMER -> ExpandedTimerCard(
                activity = activity,
                nowMs = nowMs,
                onDismiss = onDismiss,
            )

            ActivityType.DELIVERY -> ExpandedDeliveryCard(
                activity = activity,
                onDismiss = onDismiss,
                onOpen = onOpenActivity,
            )

            ActivityType.NAVIGATION -> ExpandedNavigationCard(
                activity = activity,
                accent = accentOverride,
                onOpen = onOpenActivity,
                onDismiss = onDismiss,
            )

            ActivityType.RECORDING -> ExpandedRecordingCard(
                activity = activity,
                nowMs = nowMs,
                onStop = onDismiss,
            )

            ActivityType.OTP -> ExpandedOtpCard(
                activity = activity,
                onCopy = onCopyOtp,
                onDismiss = onDismiss,
            )

            ActivityType.BATTERY -> ExpandedBatteryCard(
                activity = activity,
                onDismiss = onDismiss,
            )

            ActivityType.FLASHLIGHT -> ExpandedFlashlightCard(
                activity = activity,
                onTurnOff = onDismiss,
            )

            ActivityType.AUDIO_DEVICE,
            ActivityType.RINGER,
            ActivityType.VOLUME,
            ActivityType.CONNECTIVITY -> ExpandedSystemEventCard(
                activity = activity,
                onDismiss = onDismiss,
                accentOverride = accentOverride,
            )

            ActivityType.ALERT -> ExpandedAlertCard(
                activity = activity,
                onDismiss = onDismiss,
                onOpen = onOpenActivity,
                accentOverride = accentOverride,
            )
        }

        // Small chip indicator when a second activity is queued in the background
        if (calibration.showSecondaryChip && secondary != null && activity.type != ActivityType.CALL) {
            val secAccent = IslandTokens.accentFor(secondary, calibration.expandAccentMode)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(secAccent.copy(alpha = 0.22f))
                    .clickable(onClick = onSecondaryTap),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = iconForActivity(secondary),
                    contentDescription = "Switch to ${secondary.title}",
                    tint = secAccent,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}

@Composable
private fun ExpandedCallCard(
    activity: IslandActivity,
    nowMs: Long,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onOpen: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ActivityArtworkBadge(
            activity = activity,
            size = 48.dp,
            cornerRadius = 24.dp,
            iconSize = 24.dp,
            modifier = Modifier.clickable(onClick = onOpen),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpen),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = if (activity.isIncomingCall) {
                    activity.subtitle.ifBlank { "Incoming call" }
                } else {
                    formatActivityTime(activity, nowMs)
                },
                color = if (activity.isIncomingCall) IslandTokens.InkSecondary else IslandTokens.TalkGreen,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(
                text = activity.title,
                color = IslandTokens.InkPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        RoundActionButton(
            icon = Icons.Rounded.CallEnd,
            contentDescription = activity.declineLabel,
            background = IslandTokens.CallRed,
            iconTint = Color.White,
            size = 46.dp,
            onClick = onDecline,
        )

        if (activity.isIncomingCall) {
            RoundActionButton(
                icon = Icons.Rounded.Call,
                contentDescription = activity.answerLabel,
                background = IslandTokens.CallGreen,
                iconTint = Color.White,
                size = 46.dp,
                onClick = onAnswer,
            )
        }
    }
}

@Composable
private fun ExpandedMediaCard(
    activity: IslandActivity,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrev: () -> Unit,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
) {
    val progress = activity.clampedProgress ?: 0.35f

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ActivityArtworkBadge(
                activity = activity,
                size = 50.dp,
                cornerRadius = 12.dp,
                iconSize = 24.dp,
                modifier = Modifier.clickable(onClick = onOpen),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpen),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = activity.title,
                    color = IslandTokens.InkPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = activity.subtitle.ifBlank { "Playing" },
                    color = IslandTokens.InkSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IslandLevelMeter(
                active = activity.isPlaying,
                color = IslandTokens.Pink,
                barCount = 5,
                barWidth = 3.dp,
                barGap = 2.dp,
                height = 18.dp,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = formatClockMs(activity.positionMs),
                color = IslandTokens.InkTertiary,
                fontSize = 11.sp,
            )
            IslandLinearProgress(
                progress = progress,
                color = IslandTokens.InkPrimary,
                height = 4.dp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (activity.durationMs > 0L) formatClockMs(activity.durationMs) else "--:--",
                color = IslandTokens.InkTertiary,
                fontSize = 11.sp,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            RoundActionButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Dismiss media",
                background = IslandTokens.Fill,
                iconTint = IslandTokens.InkSecondary,
                size = 34.dp,
                onClick = onDismiss,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous track",
                    tint = IslandTokens.InkPrimary,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onSkipPrev)
                        .padding(2.dp),
                )
                RoundActionButton(
                    icon = if (activity.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (activity.isPlaying) "Pause" else "Play",
                    background = Color.White,
                    iconTint = Color.Black,
                    size = 40.dp,
                    onClick = onPlayPause,
                )
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next track",
                    tint = IslandTokens.InkPrimary,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onSkipNext)
                        .padding(2.dp),
                )
            }

            Spacer(modifier = Modifier.size(34.dp))
        }
    }
}

@Composable
private fun ExpandedTimerCard(
    activity: IslandActivity,
    nowMs: Long,
    onDismiss: () -> Unit,
) {
    val progress = timerProgress(activity, nowMs)
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IslandProgressRing(
            progress = progress,
            color = IslandTokens.Orange,
            size = 54.dp,
            strokeWidth = 4.dp,
        ) {
            Icon(
                imageVector = iconForActivity(ActivityType.TIMER),
                contentDescription = null,
                tint = IslandTokens.Orange,
                modifier = Modifier.size(22.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = activity.title,
                color = IslandTokens.InkSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatActivityTime(activity, nowMs),
                color = IslandTokens.Orange,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp,
                maxLines = 1,
            )
        }

        RoundActionButton(
            icon = Icons.Rounded.Close,
            contentDescription = "Dismiss timer",
            background = IslandTokens.Orange.copy(alpha = 0.22f),
            iconTint = IslandTokens.Orange,
            size = 44.dp,
            onClick = onDismiss,
        )
    }
}

@Composable
private fun ExpandedDeliveryCard(
    activity: IslandActivity,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
) {
    val progress = activity.clampedProgress ?: 0.65f
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ActivityArtworkBadge(
                activity = activity,
                size = 46.dp,
                cornerRadius = 14.dp,
                iconSize = 22.dp,
                modifier = Modifier.clickable(onClick = onOpen),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpen),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = activity.title,
                    color = IslandTokens.InkPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = activity.subtitle.ifBlank { "On the way" },
                    color = IslandTokens.Lagoon,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            RoundActionButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Dismiss delivery",
                background = IslandTokens.Fill,
                iconTint = IslandTokens.InkSecondary,
                size = 34.dp,
                onClick = onDismiss,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            IslandLinearProgress(
                progress = progress,
                color = IslandTokens.Lagoon,
                height = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Dispatched",
                    color = IslandTokens.InkTertiary,
                    fontSize = 11.sp,
                )
                Text(
                    text = "${(progress * 100).toInt()}%",
                    color = IslandTokens.Lagoon,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Arriving",
                    color = IslandTokens.InkTertiary,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun ExpandedRecordingCard(
    activity: IslandActivity,
    nowMs: Long,
    onStop: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(IslandTokens.Red.copy(alpha = 0.20f)),
            contentAlignment = Alignment.Center,
        ) {
            RecordingPulseDot(size = 16.dp)
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = activity.title,
                    color = IslandTokens.InkPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatActivityTime(activity, nowMs),
                    color = IslandTokens.Red,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            IslandLevelMeter(
                active = true,
                color = IslandTokens.Red,
                barCount = 12,
                barWidth = 3.dp,
                barGap = 3.dp,
                height = 18.dp,
            )
        }

        RoundActionButton(
            icon = Icons.Rounded.Stop,
            contentDescription = "Stop recording",
            background = IslandTokens.Red,
            iconTint = Color.White,
            size = 44.dp,
            onClick = onStop,
        )
    }
}

@Composable
private fun ExpandedAlertCard(
    activity: IslandActivity,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    accentOverride: Color? = null,
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ActivityArtworkBadge(
            activity = activity,
            size = 46.dp,
            cornerRadius = 14.dp,
            iconSize = 22.dp,
            accentOverride = accentOverride,
            modifier = Modifier.clickable(onClick = onOpen),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpen),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = activity.title,
                color = IslandTokens.InkPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (activity.subtitle.isNotBlank()) {
                Text(
                    text = activity.subtitle,
                    color = IslandTokens.InkSecondary,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        RoundActionButton(
            icon = Icons.Rounded.Close,
            contentDescription = "Dismiss alert",
            background = IslandTokens.Fill,
            iconTint = IslandTokens.InkSecondary,
            size = 36.dp,
            onClick = onDismiss,
        )
    }
}

@Composable
private fun ExpandedOtpCard(
    activity: IslandActivity,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ActivityArtworkBadge(
            activity = activity,
            size = 46.dp,
            cornerRadius = 14.dp,
            iconSize = 22.dp,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = activity.subtitle.ifBlank { "Verification code" },
                color = IslandTokens.InkSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = activity.otpCode ?: activity.title,
                color = IslandTokens.Lagoon,
                fontSize = 26.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                maxLines = 1,
            )
        }

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(IslandTokens.Lagoon)
                .clickable(onClick = onCopy)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy OTP",
                tint = Color.Black,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "Copy",
                color = Color.Black,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        RoundActionButton(
            icon = Icons.Rounded.Close,
            contentDescription = "Dismiss OTP",
            background = IslandTokens.Fill,
            iconTint = IslandTokens.InkSecondary,
            size = 34.dp,
            onClick = onDismiss,
        )
    }
}

@Composable
private fun ExpandedBatteryCard(
    activity: IslandActivity,
    onDismiss: () -> Unit,
) {
    val accent = IslandTokens.accentFor(activity)
    val progress = activity.clampedProgress ?: 0.5f

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IslandProgressRing(
            progress = progress,
            color = accent,
            size = 54.dp,
            strokeWidth = 4.5.dp,
        ) {
            Icon(
                imageVector = iconForActivity(activity),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = activity.title,
                    color = accent,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = activity.subtitle,
                    color = IslandTokens.InkSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            IslandLinearProgress(
                progress = progress,
                color = accent,
                height = 5.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        RoundActionButton(
            icon = Icons.Rounded.Close,
            contentDescription = "Dismiss battery",
            background = IslandTokens.Fill,
            iconTint = IslandTokens.InkSecondary,
            size = 34.dp,
            onClick = onDismiss,
        )
    }
}

@Composable
private fun ExpandedFlashlightCard(
    activity: IslandActivity,
    onTurnOff: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ActivityArtworkBadge(
            activity = activity,
            size = 46.dp,
            cornerRadius = 23.dp,
            iconSize = 22.dp,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = activity.title,
                color = IslandTokens.Yellow,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Text(
                text = activity.subtitle.ifBlank { "Rear torch active" },
                color = IslandTokens.InkSecondary,
                fontSize = 13.sp,
                maxLines = 1,
            )
        }

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(IslandTokens.Yellow)
                .clickable(onClick = onTurnOff)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = "Turn off flashlight",
                tint = Color.Black,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "Off",
                color = Color.Black,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ExpandedSystemEventCard(
    activity: IslandActivity,
    onDismiss: () -> Unit,
    accentOverride: Color? = null,
) {
    val accent = accentOverride ?: IslandTokens.accentFor(activity)
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ActivityArtworkBadge(
            activity = activity,
            size = 46.dp,
            cornerRadius = 23.dp,
            iconSize = 22.dp,
            accentOverride = accentOverride,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = activity.title,
                color = IslandTokens.InkPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (activity.type == ActivityType.VOLUME && activity.clampedProgress != null) {
                IslandLinearProgress(
                    progress = activity.clampedProgress ?: 0f,
                    color = accent,
                    height = 5.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (activity.subtitle.isNotBlank()) {
                Text(
                    text = activity.subtitle,
                    color = accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        RoundActionButton(
            icon = Icons.Rounded.Close,
            contentDescription = "Dismiss",
            background = IslandTokens.Fill,
            iconTint = IslandTokens.InkSecondary,
            size = 34.dp,
            onClick = onDismiss,
        )
    }
}

@Composable
private fun ExpandedNavigationCard(
    activity: IslandActivity,
    accent: Color,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onOpen),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = iconForActivity(activity),
                    contentDescription = activity.statusTag ?: "Navigation",
                    tint = accent,
                    modifier = Modifier.size(28.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = activity.title,
                    color = IslandTokens.InkPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (activity.subtitle.isNotBlank()) {
                    Text(
                        text = activity.subtitle,
                        color = IslandTokens.InkSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            RoundActionButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Dismiss navigation",
                background = IslandTokens.Fill,
                iconTint = IslandTokens.InkSecondary,
                size = 34.dp,
                onClick = onDismiss,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val etaBadge = activity.navEta ?: activity.navDistance ?: "Live route"
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = etaBadge,
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }

            Text(
                text = "Tap to open Maps",
                color = IslandTokens.InkTertiary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun RoundActionButton(
    icon: ImageVector,
    contentDescription: String,
    background: Color,
    iconTint: Color,
    size: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(size * 0.50f),
        )
    }
}
