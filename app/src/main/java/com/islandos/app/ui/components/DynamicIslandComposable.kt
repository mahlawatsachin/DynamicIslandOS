package com.islandos.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.islandos.app.bridge.MindSpaceBridge
import com.islandos.app.intelligence.ContextMonitor
import com.islandos.app.model.ActivityType
import com.islandos.app.model.CalibrationSettings
import com.islandos.app.model.IslandActivity
import com.islandos.app.model.IslandState
import com.islandos.app.model.RippleTrigger
import com.islandos.app.ui.effects.IslandRippleOverlay
import com.islandos.app.ui.effects.frostedBackdrop
import com.islandos.app.ui.effects.liquidContentBlur
import com.islandos.app.ui.effects.rememberAutoDimFactor
import com.islandos.app.ui.effects.rememberBurnInOffset
import com.islandos.app.ui.theme.IslandTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

// Unified overshoot morph spring (0f = Compact/Split/Idle, 1f = Expanded)
private val IslandMorphSpring = spring<Float>(
    dampingRatio = 0.68f,
    stiffness = 360f,
)
// Independent axis springs for Idle <-> Compact <-> Split transitions (width slightly leads height)
private val IslandWidthSpring = spring<Dp>(
    dampingRatio = 0.72f,
    stiffness = 380f,
)
private val IslandHeightSpring = spring<Dp>(
    dampingRatio = 0.76f,
    stiffness = 300f,
)
private val SplitBubbleSpringDp = spring<Dp>(
    dampingRatio = 0.70f,
    stiffness = 340f,
)
private val SplitBubbleSpringFloat = spring<Float>(
    dampingRatio = 0.70f,
    stiffness = 340f,
)
private val PressSquishSpring = spring<Float>(
    dampingRatio = 0.68f,
    stiffness = 600f,
)
private val ContentScaleEnterSpring = spring<Float>(
    dampingRatio = 0.75f,
    stiffness = 400f,
)
private val HairlineFadeSpring = spring<Float>(
    dampingRatio = 0.82f,
    stiffness = 360f,
)
private val DragSnapBackSpring = spring<Float>(
    dampingRatio = 0.68f,
    stiffness = 420f,
)

object IslandDimensions {
    val ExpandedWidth: Dp = 356.dp
    val CompactDefaultWidth: Dp = 212.dp
    val SplitPrimaryWidth: Dp = 178.dp
    val SplitBubbleGap: Dp = 6.dp
    val ExpandedCornerRadius: Dp = 32.dp

    fun expandedHeightFor(type: ActivityType): Dp = when (type) {
        ActivityType.CALL -> 96.dp
        ActivityType.MEDIA -> 188.dp
        ActivityType.TIMER -> 114.dp
        ActivityType.DELIVERY -> 142.dp
        ActivityType.RECORDING -> 108.dp
        ActivityType.OTP -> 112.dp
        ActivityType.UPI -> 132.dp
        ActivityType.MEETING -> 134.dp
        ActivityType.THERMAL -> 104.dp
        ActivityType.BATTERY -> 118.dp
        ActivityType.AUDIO_DEVICE -> 96.dp
        ActivityType.RINGER -> 92.dp
        ActivityType.VOLUME -> 100.dp
        ActivityType.FLASHLIGHT -> 98.dp
        ActivityType.CONNECTIVITY -> 94.dp
        ActivityType.NAVIGATION -> 124.dp
        ActivityType.SPEED -> 104.dp
        ActivityType.CLIPBOARD -> 138.dp
        ActivityType.MINDSPACE -> 92.dp
        ActivityType.PRIVACY -> 92.dp
        ActivityType.ALERT -> 156.dp
    }

    fun expandedHeightFor(type: ActivityType, calibration: CalibrationSettings): Dp =
        (expandedHeightFor(type) + calibration.expandedHeightOffsetDp.dp).coerceAtLeast(80.dp)
}

private fun tnumStyle(
    letterSpacingSp: Float = -0.2f,
): TextStyle = TextStyle(
    fontFeatureSettings = IslandTokens.TabularNumerals,
    letterSpacing = letterSpacingSp.sp,
)

/**
 * Pure Jetpack Compose 4-state `islandcn` Dynamic Island upgraded with:
 * - 120Hz `Canvas` + `Animatable` radial ripples & breathing aura
 * - OLED burn-in shift, Smart Auto-Dimming, and Android 12+ `RenderEffect` frosted blur
 * - Interactive Media Seekbar + Palette album-art tint + Audio Output switcher
 * - UPI Flash, Meeting Join, Grouped Message + Mute 1h, Quick-Reply chips, PNR/Tracking Copy
 * - MindSpace smart auto-routing Save buttons + Detachable floating chip action
 * - Horizontal pill swipe (skip track / cycle notifications) + idle cutout shortcuts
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
    rippleTrigger: RippleTrigger = RippleTrigger(),
    onSeekMedia: (IslandActivity, Long) -> Unit = { _, _ -> },
    onOpenAudioOutput: () -> Unit = {},
    onQuickReply: (IslandActivity, String) -> Unit = { _, _ -> },
    onMutePackage1h: (IslandActivity) -> Unit = {},
    onSaveToMindSpace: (IslandActivity) -> Unit = {},
    onOpenUrl: (String?) -> Unit = {},
    onShareText: (String?) -> Unit = {},
    onCopyText: (String, String) -> Unit = { _, _ -> },
    onCopyTracking: (IslandActivity) -> Unit = {},
    onDetachActivity: (IslandActivity) -> Unit = {},
    onSwipeHorizontal: (Boolean) -> Unit = {},
    onIdleSingleTap: () -> Unit = {},
    onIdleDoubleTap: () -> Unit = {},
    onIdleLongPress: () -> Unit = {},
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current
    val baseHeight = calibration.pillHeightDp.dp
    val idleWidth = calibration.pillWidthDp.dp

    val burnInOffset by rememberBurnInOffset(
        enabled = calibration.burnInProtectionEnabled && state is IslandState.Idle
    )
    val sleepActive = remember(
        calibration.sleepModeEnabled,
        calibration.sleepStartHour,
        calibration.sleepStartMinute,
        calibration.sleepEndHour,
        calibration.sleepEndMinute,
    ) {
        ContextMonitor.isNightWindowActive(calibration)
    }
    val dimFactor by rememberAutoDimFactor(
        enabled = calibration.autoDimEnabled,
        sleepActive = sleepActive,
    )

    var isRippleActive by remember { mutableStateOf(false) }

    // Tactile press-squish & rubber-band drag elasticity (all GPU-driven in graphicsLayer)
    var isPressed by remember { mutableStateOf(false) }
    val dragOffsetX = remember { Animatable(0f) }
    val dragOffsetY = remember { Animatable(0f) }
    var lastIdleTapMs by remember { mutableLongStateOf(0L) }

    val isExpanded = state is IslandState.Expanded
    val morphProgress = remember { Animatable(if (isExpanded) 1f else 0f) }
    LaunchedEffect(isExpanded) {
        morphProgress.animateTo(
            targetValue = if (isExpanded) 1f else 0f,
            animationSpec = IslandMorphSpring,
        )
    }

    // Track collapsed baseline width/height independently (width leads height)
    val collapsedBaseWidth = when (state) {
        is IslandState.Idle -> if (calibration.showIdleCutout) idleWidth else 0.dp
        is IslandState.Compact -> maxOf(idleWidth + 88.dp, IslandDimensions.CompactDefaultWidth)
        is IslandState.Split -> maxOf(idleWidth + 52.dp, IslandDimensions.SplitPrimaryWidth)
        is IslandState.Expanded -> {
            if (state.secondary != null) maxOf(idleWidth + 52.dp, IslandDimensions.SplitPrimaryWidth)
            else maxOf(idleWidth + 88.dp, IslandDimensions.CompactDefaultWidth)
        }
    }
    val collapsedBaseHeight = when (state) {
        is IslandState.Idle -> if (calibration.showIdleCutout) baseHeight else 0.dp
        else -> baseHeight.coerceAtLeast(36.dp)
    }
    val animatedCollapsedW by animateDpAsState(targetValue = collapsedBaseWidth, animationSpec = IslandWidthSpring, label = "cw")
    val animatedCollapsedH by animateDpAsState(targetValue = collapsedBaseHeight, animationSpec = IslandHeightSpring, label = "ch")

    val expandedTargetW = calibration.expandedWidthDp.coerceIn(280, 390).dp
    val expandedTargetH = if (state is IslandState.Expanded) {
        IslandDimensions.expandedHeightFor(state.activity.type, calibration)
    } else {
        IslandDimensions.expandedHeightFor(ActivityType.ALERT, calibration)
    }
    val expandedCornerTarget = if (calibration.expandedCornerRadiusDp == 28) {
        IslandDimensions.ExpandedCornerRadius
    } else {
        calibration.expandedCornerRadiusDp.coerceIn(16, 36).dp
    }

    // Staggered single-Animatable interpolation: width slightly leads height for liquid squash-and-stretch
    val rawM = morphProgress.value
    val widthM = (rawM * 1.05f).coerceIn(-0.08f, 1.12f)
    val heightM = rawM.coerceIn(-0.06f, 1.10f)
    val cornerM = rawM.coerceIn(0f, 1f)

    val safeWidth = lerp(animatedCollapsedW, expandedTargetW, widthM).coerceAtLeast(0.dp)
    val safeHeight = lerp(animatedCollapsedH, expandedTargetH, heightM).coerceAtLeast(0.dp)
    val safeCorner = lerp((animatedCollapsedH / 2f), expandedCornerTarget, cornerM).coerceAtLeast(0.dp)

    val bubbleSize by animateDpAsState(
        targetValue = if (state is IslandState.Split) baseHeight.coerceAtLeast(36.dp) else 0.dp,
        animationSpec = SplitBubbleSpringDp,
        label = "bs",
    )
    val bubbleGap by animateDpAsState(
        targetValue = if (state is IslandState.Split) IslandDimensions.SplitBubbleGap else 0.dp,
        animationSpec = SplitBubbleSpringDp,
        label = "bg",
    )

    val pressScaleX by animateFloatAsState(
        targetValue = if (isPressed) 1.04f else 1f,
        animationSpec = PressSquishSpring,
        label = "psx",
    )
    val pressScaleY by animateFloatAsState(
        targetValue = if (isPressed) 1.04f else 1f,
        animationSpec = PressSquishSpring,
        label = "psy",
    )

    // True Hardware Cutout Fusion:
    // Pure #000000 opaque, zero visible border, zero shadow in Idle / Compact / Split.
    // Hairline specular border (0.08f) fades in ONLY with morphProgress or active color ripple.
    val userMaxBorder = (calibration.borderOpacityPercent.coerceIn(0, 40) / 100f)
    val maxHairlineAlpha = minOf(0.08f, userMaxBorder.takeIf { it > 0f } ?: 0.08f) * dimFactor
    val rippleBorderTarget = if (isRippleActive) 1f else 0f
    val rippleBorderFade by animateFloatAsState(
        targetValue = rippleBorderTarget,
        animationSpec = HairlineFadeSpring,
        label = "ripple_border",
    )
    val effectiveHairlineAlpha = (maxOf(rawM.coerceIn(0f, 1f), rippleBorderFade) * maxHairlineAlpha)
        .coerceIn(0f, 0.08f)

    val animatedElevation by animateDpAsState(
        targetValue = if (isExpanded) 20.dp else 0.dp,
        animationSpec = IslandHeightSpring,
        label = "elev",
    )

    val safeBubbleSize = bubbleSize.coerceAtLeast(0.dp)
    val safeBubbleGap = bubbleGap.coerceAtLeast(0.dp)

    val pillShape = RoundedCornerShape(safeCorner)
    val bgAlpha = if (isExpanded) {
        calibration.expandedBgOpacityPercent.coerceIn(75, 100) / 100f
    } else {
        1f // 100% opaque pure #000000 cutout fusion
    }
    val safeElevation = animatedElevation.coerceAtLeast(0.dp)

    val activeType = when (state) {
        is IslandState.Compact -> state.activity.type
        is IslandState.Split -> state.primary.type
        is IslandState.Expanded -> state.activity.type
        IslandState.Idle -> null
    }

    val bubbleSlidePx = with(density) { 42.dp.toPx() }

    // Top-anchored Row so the top edge stays pinned to the camera cutout while expanding downward & outward.
    // Gesture detector wraps the FULL visible pill Box OUTSIDE Modifier.clip() for reliable tap-to-expand.
    Row(
        modifier = modifier
            .offset {
                if (state is IslandState.Idle) burnInOffset else IntOffset.Zero
            }
            .pointerInput(
                state,
                calibration.showIdleCutout,
                calibration.swipeUpToCollapse,
                calibration.pillSwipeEnabled,
            ) {
                val enabled = state !is IslandState.Idle || calibration.showIdleCutout
                if (!enabled) return@pointerInput

                // Generous tap slop near camera cutout prevents thumb micro-jitter from cancelling taps
                val effectiveTapSlop = maxOf(viewConfig.touchSlop * 1.6f, 24f)
                val longPressTimeoutMs = 450L
                val doubleTapTimeoutMs = 260L

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                    val downTime = System.currentTimeMillis()
                    val startX = down.position.x
                    val startY = down.position.y
                    var totalDx = 0f
                    var totalDy = 0f
                    var dragged = false
                    var longPressTriggered = false

                    isPressed = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                    val longPressJob = scope.launch {
                        delay(longPressTimeoutMs)
                        if (!dragged && isPressed) {
                            longPressTriggered = true
                            isPressed = false
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (state is IslandState.Idle) onIdleLongPress() else onLongPress()
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break

                            if (!change.pressed) {
                                val wasConsumedByChild = change.isConsumed
                                if (!dragged && !longPressTriggered && !wasConsumedByChild) {
                                    if (state is IslandState.Idle) {
                                        if (downTime - lastIdleTapMs <= doubleTapTimeoutMs) {
                                            lastIdleTapMs = 0L
                                            onIdleDoubleTap()
                                        } else {
                                            lastIdleTapMs = downTime
                                            onIdleSingleTap()
                                        }
                                    } else {
                                        onTap()
                                    }
                                } else if (dragged && state !is IslandState.Idle) {
                                    if (calibration.swipeUpToCollapse &&
                                        state is IslandState.Expanded &&
                                        totalDy < -36f
                                    ) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSwipeUp()
                                    } else if (calibration.pillSwipeEnabled && abs(totalDx) > 54f && abs(totalDx) > abs(totalDy)) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSwipeHorizontal(totalDx < 0f)
                                    }
                                }
                                break
                            }

                            if (change.isConsumed && !dragged) {
                                isPressed = false
                                longPressJob.cancel()
                                continue
                            }

                            totalDx = change.position.x - startX
                            totalDy = change.position.y - startY

                            if (!dragged && (abs(totalDx) > effectiveTapSlop || abs(totalDy) > effectiveTapSlop)) {
                                dragged = true
                                longPressJob.cancel()
                            }

                            if (dragged) {
                                val dampedX = rubberBand(totalDx, limit = 26f, resistance = 110f)
                                val dampedY = rubberBand(totalDy, limit = 22f, resistance = 120f)
                                scope.launch {
                                    dragOffsetX.snapTo(dampedX)
                                    dragOffsetY.snapTo(dampedY)
                                }
                            }
                        }
                    } finally {
                        longPressJob.cancel()
                        isPressed = false
                        scope.launch {
                            dragOffsetX.animateTo(0f, animationSpec = DragSnapBackSpring)
                        }
                        scope.launch {
                            dragOffsetY.animateTo(0f, animationSpec = DragSnapBackSpring)
                        }
                    }
                }
            },
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.Center,
    ) {
        // Primary Pill (higher zIndex so the Split bubble slides out from behind it)
        Box(
            modifier = Modifier
                .zIndex(2f)
                .graphicsLayer {
                    val pullStretch = (dragOffsetY.value / 160f).coerceIn(-0.04f, 0.06f)
                    val pullSquashX = -pullStretch * 0.35f
                    scaleX = (pressScaleX + pullSquashX).coerceIn(0.95f, 1.08f)
                    scaleY = (pressScaleY + pullStretch).coerceIn(0.95f, 1.09f)
                    translationX = dragOffsetX.value
                    translationY = dragOffsetY.value
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
                .width(safeWidth)
                .height(safeHeight)
                .shadow(
                    elevation = safeElevation,
                    shape = pillShape,
                    ambientColor = Color.Black.copy(alpha = if (isExpanded) 0.72f else 0f),
                    spotColor = Color.Black.copy(alpha = if (isExpanded) 0.72f else 0f),
                )
                .drawBehind {
                    // Fluid pill-to-squircle OLED surface drawn directly on Canvas (zero nested Boxes)
                    val cr = CornerRadius(safeCorner.toPx(), safeCorner.toPx())
                    drawRoundRect(
                        color = IslandTokens.OledBlack.copy(alpha = bgAlpha),
                        cornerRadius = cr,
                    )
                    if (effectiveHairlineAlpha > 0.002f) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = effectiveHairlineAlpha),
                            cornerRadius = cr,
                            style = Stroke(width = 0.75.dp.toPx()),
                        )
                    }
                }
                .clip(pillShape),
            contentAlignment = Alignment.TopCenter,
        ) {
            // Subtle Android 12+ RenderEffect frosted glass backdrop behind expanded card
            if (isExpanded && calibration.frostedBlurEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.04f * dimFactor))
                        .frostedBackdrop(enabled = true, blurRadiusPx = 22f),
                )
            }

            // 120Hz radial ripple & breathing border aura
            IslandRippleOverlay(
                trigger = rippleTrigger,
                rippleEnabled = calibration.rippleEnabled,
                rippleStyle = calibration.rippleStyle,
                activeType = activeType,
                cornerRadius = safeCorner,
                dimFactor = dimFactor,
                modifier = Modifier.fillMaxSize(),
                onActiveChange = { active -> isRippleActive = active },
            )

            // iOS signature content crossfade: scale + fade + API 31+ animated blur (8dp -> 0dp / 0dp -> 6dp)
            AnimatedContent(
                targetState = state,
                transitionSpec = {
                    (fadeIn(tween(durationMillis = 180, delayMillis = 50)) +
                        scaleIn(initialScale = 0.85f, animationSpec = ContentScaleEnterSpring)) togetherWith
                        (fadeOut(tween(durationMillis = 90)) + scaleOut(targetScale = 0.90f))
                },
                contentKey = { target ->
                    when (target) {
                        is IslandState.Idle -> "idle"
                        is IslandState.Compact -> "compact:${target.activity.id}:${target.activity.type}"
                        is IslandState.Split -> "split:${target.primary.id}:${target.primary.type}"
                        is IslandState.Expanded -> "expanded:${target.activity.id}:${target.activity.type}"
                    }
                },
                modifier = Modifier.fillMaxSize(),
                label = "island_content",
            ) { current ->
                val contentBlur by transition.animateDp(
                    transitionSpec = {
                        when {
                            targetState == EnterExitState.Visible -> tween(durationMillis = 200, delayMillis = 30)
                            else -> tween(durationMillis = 95)
                        }
                    },
                    label = "content_blur",
                ) { enterExit ->
                    when (enterExit) {
                        EnterExitState.PreEnter -> 8.dp
                        EnterExitState.Visible -> 0.dp
                        EnterExitState.PostExit -> 6.dp
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .liquidContentBlur { contentBlur },
                    contentAlignment = Alignment.Center,
                ) {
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
                            onSeekMedia = { pos -> onSeekMedia(current.activity, pos) },
                            onOpenAudioOutput = onOpenAudioOutput,
                            onAnswerCall = { onAnswerCall(current.activity) },
                            onDeclineCall = { onDeclineCall(current.activity) },
                            onDismiss = { onDismiss(current.activity) },
                            onOpenActivity = { onOpenActivity(current.activity) },
                            onSecondaryTap = onSecondaryTap,
                            onCopyOtp = { onCopyOtp(current.activity) },
                            onQuickReply = { reply -> onQuickReply(current.activity, reply) },
                            onMute1h = { onMutePackage1h(current.activity) },
                            onSaveMindSpace = { onSaveToMindSpace(current.activity) },
                            onOpenUrl = onOpenUrl,
                            onShareText = onShareText,
                            onCopyText = onCopyText,
                            onCopyTracking = { onCopyTracking(current.activity) },
                            onDetach = { onDetachActivity(current.activity) },
                        )
                    }
                }
            }
        }

        // Organic Split Bubble sliding out from behind the primary pill
        AnimatedVisibility(
            visible = state is IslandState.Split,
            enter = fadeIn(tween(150)) + scaleIn(
                initialScale = 0.4f,
                animationSpec = SplitBubbleSpringFloat,
            ),
            exit = fadeOut(tween(100)) + scaleOut(
                targetScale = 0.4f,
                animationSpec = tween(110),
            ),
            modifier = Modifier.zIndex(1f),
        ) {
            val secondary = (state as? IslandState.Split)?.secondary
            val slideFactor by transition.animateDp(
                transitionSpec = { SplitBubbleSpringDp },
                label = "bubble_slide",
            ) { enterExit ->
                if (enterExit == EnterExitState.Visible) 0.dp else (-bubbleSlidePx / density.density).dp
            }
            if (secondary != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.graphicsLayer {
                        translationX = slideFactor.toPx() + dragOffsetX.value * 0.55f
                        translationY = dragOffsetY.value * 0.7f
                        scaleX = pressScaleX
                        scaleY = pressScaleY
                    },
                ) {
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

private fun rubberBand(offset: Float, limit: Float, resistance: Float): Float {
    val absOffset = abs(offset)
    val damped = (absOffset / (1f + absOffset / resistance)).coerceAtMost(limit)
    return if (offset >= 0f) damped else -damped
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
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f)),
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

    // Generous symmetric horizontal breathing padding balanced around the camera cutout
    val horizontalPad by animateDpAsState(
        targetValue = if (isSplitPrimary) 11.dp else 14.dp,
        animationSpec = IslandWidthSpring,
        label = "cpad",
    )

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPad.coerceAtLeast(8.dp)),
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
                        Text("REC", color = IslandTokens.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    }
                }
            }
            ActivityType.PRIVACY -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    RecordingPulseDot(size = 8.dp, color = accent)
                }
            }
            else -> {
                ActivityArtworkBadge(
                    activity = activity,
                    size = 22.dp,
                    cornerRadius = if (activity.type == ActivityType.MEDIA) 6.dp else 11.dp,
                    iconSize = 13.dp,
                    accentOverride = accent,
                )
            }
        }

        // Trailing slot
        when (activity.type) {
            ActivityType.MEDIA -> IslandLevelMeter(active = activity.isPlaying, color = accent, barCount = 4, barWidth = 2.5.dp, barGap = 2.dp, height = 14.dp)

            ActivityType.TIMER -> {
                val progress = timerProgress(activity, nowMs)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (!isSplitPrimary) {
                        Text(formatActivityTime(activity, nowMs), color = IslandTokens.Orange, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, style = tnumStyle(-0.3f), maxLines = 1)
                    }
                    IslandProgressRing(progress = progress, color = IslandTokens.Orange, size = 18.dp, strokeWidth = 2.2.dp)
                }
            }

            ActivityType.DELIVERY -> {
                val progress = activity.clampedProgress ?: 0.65f
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (!isSplitPrimary && activity.subtitle.isNotBlank()) {
                        Text(activity.subtitle.take(8), color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, style = tnumStyle(-0.2f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IslandProgressRing(progress = progress, color = accent, size = 18.dp, strokeWidth = 2.2.dp)
                }
            }

            ActivityType.CALL -> {
                if (activity.isIncomingCall) {
                    IslandLevelMeter(active = true, color = IslandTokens.CallGreen, barCount = 3, height = 13.dp)
                } else {
                    Text(formatActivityTime(activity, nowMs), color = IslandTokens.TalkGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, style = tnumStyle(-0.3f), maxLines = 1)
                }
            }

            ActivityType.RECORDING -> Text(formatActivityTime(activity, nowMs), color = IslandTokens.InkPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, style = tnumStyle(-0.3f), maxLines = 1)

            ActivityType.BATTERY -> {
                val progress = activity.clampedProgress ?: 0.5f
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (!isSplitPrimary) {
                        Text(activity.title, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, style = tnumStyle(-0.3f), maxLines = 1)
                    }
                    IslandProgressRing(progress = progress, color = accent, size = 18.dp, strokeWidth = 2.4.dp)
                }
            }

            ActivityType.UPI -> Text(
                text = activity.upiAmount ?: activity.title,
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                style = tnumStyle(-0.3f),
                maxLines = 1,
            )

            ActivityType.OTP -> Text(
                text = if (isSplitPrimary) "OTP" else activity.title,
                color = accent,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                style = tnumStyle(0.8f),
                maxLines = 1,
            )

            ActivityType.MEETING -> Text(if (isSplitPrimary) "Meet" else "Join", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.1).sp, maxLines = 1)
            ActivityType.THERMAL -> Text(activity.title, color = IslandTokens.Red, fontSize = 12.sp, fontWeight = FontWeight.Bold, style = tnumStyle(-0.2f), maxLines = 1)
            ActivityType.SPEED -> Text(activity.title, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, style = tnumStyle(-0.3f), maxLines = 1)
            ActivityType.CLIPBOARD -> Text(if (activity.url != null) "Link" else "Copied", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            ActivityType.MINDSPACE -> Text("Saved ✓", color = IslandTokens.Lagoon, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.1).sp, maxLines = 1)
            ActivityType.PRIVACY -> Text(activity.title.take(10), color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)

            ActivityType.RINGER, ActivityType.FLASHLIGHT, ActivityType.CONNECTIVITY -> {
                val label = if (activity.type == ActivityType.FLASHLIGHT) "ON" else activity.title.take(10)
                Text(label, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            ActivityType.AUDIO_DEVICE -> {
                if (!isSplitPrimary) {
                    Text(if (activity.statusTag == "disconnected") "Off" else activity.title.take(10), color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(accent))
                }
            }

            ActivityType.VOLUME -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (!isSplitPrimary) {
                        IslandLinearProgress(progress = activity.clampedProgress ?: 0f, color = accent, height = 4.dp, modifier = Modifier.width(38.dp))
                    }
                    Text(activity.title, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, style = tnumStyle(-0.2f), maxLines = 1)
                }
            }

            ActivityType.NAVIGATION -> {
                val navLabel = activity.navDistance ?: activity.navEta ?: "NAV"
                Text(if (isSplitPrimary) navLabel.take(6) else navLabel.take(10), color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, style = tnumStyle(-0.2f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            ActivityType.ALERT -> {
                if (!isSplitPrimary) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(activity.title.take(8), color = IslandTokens.InkPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.2).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (activity.groupCount > 1) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.25f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            ) {
                                Text("+${activity.groupCount}", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, style = tnumStyle(0f))
                            }
                        }
                    }
                } else {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(accent))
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
    val accent = IslandTokens.accentFor(activity)

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(IslandTokens.OledBlack)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        when (activity.type) {
            ActivityType.TIMER, ActivityType.DELIVERY -> {
                IslandProgressRing(progress = timerProgress(activity, nowMs), color = accent, size = (size - 8.dp).coerceAtLeast(22.dp), strokeWidth = 2.2.dp) {
                    Icon(iconForActivity(activity), contentDescription = activity.title, tint = accent, modifier = Modifier.size(13.dp))
                }
            }
            ActivityType.MEDIA -> IslandLevelMeter(active = activity.isPlaying, color = accent, barCount = 3, barWidth = 2.5.dp, barGap = 2.dp, height = 13.dp)
            ActivityType.RECORDING, ActivityType.PRIVACY -> RecordingPulseDot(size = 10.dp, color = accent)
            else -> ActivityArtworkBadge(activity = activity, size = 24.dp, cornerRadius = 12.dp, iconSize = 14.dp, accentOverride = accent)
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
    onSeekMedia: (Long) -> Unit,
    onOpenAudioOutput: () -> Unit,
    onAnswerCall: () -> Unit,
    onDeclineCall: () -> Unit,
    onDismiss: () -> Unit,
    onOpenActivity: () -> Unit,
    onSecondaryTap: () -> Unit,
    onCopyOtp: () -> Unit,
    onQuickReply: (String) -> Unit,
    onMute1h: () -> Unit,
    onSaveMindSpace: () -> Unit,
    onOpenUrl: (String?) -> Unit,
    onShareText: (String?) -> Unit,
    onCopyText: (String, String) -> Unit,
    onCopyTracking: () -> Unit,
    onDetach: () -> Unit,
) {
    val nowMs by rememberNowMs(intervalMs = if (activity.type == ActivityType.TIMER || activity.type == ActivityType.CALL || activity.type == ActivityType.RECORDING) 250L else 1_000L)
    val accent = IslandTokens.accentFor(activity, calibration.expandAccentMode)
    val canDetach = calibration.detachableChipEnabled && (
        activity.type == ActivityType.TIMER ||
            activity.type == ActivityType.CALL ||
            activity.type == ActivityType.SPEED ||
            activity.type == ActivityType.NAVIGATION
        )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        when (activity.type) {
            ActivityType.CALL -> ExpandedCallCard(activity, nowMs, onAnswerCall, onDeclineCall, onOpenActivity)
            ActivityType.MEDIA -> ExpandedMediaCard(activity, accent, onPlayPause, onSkipNext, onSkipPrev, onSeekMedia, onOpenAudioOutput, onDismiss, onOpenActivity)
            ActivityType.TIMER -> ExpandedTimerCard(activity, nowMs, onDismiss)
            ActivityType.DELIVERY -> ExpandedDeliveryCard(activity, accent, calibration.mindSpaceEnabled, onSaveMindSpace, onCopyTracking, onDismiss, onOpenActivity)
            ActivityType.NAVIGATION -> ExpandedNavigationCard(activity, accent, calibration.mindSpaceEnabled, onSaveMindSpace, onOpenActivity, onDismiss)
            ActivityType.RECORDING -> ExpandedRecordingCard(activity, nowMs, onDismiss)
            ActivityType.OTP -> ExpandedOtpCard(activity, onCopyOtp, onDismiss)
            ActivityType.UPI -> ExpandedUpiCard(activity, accent, calibration.mindSpaceEnabled, onSaveMindSpace, onDismiss)
            ActivityType.MEETING -> ExpandedMeetingCard(activity, accent, calibration.mindSpaceEnabled, { onOpenUrl(activity.meetingUrl) }, onSaveMindSpace, onDismiss)
            ActivityType.THERMAL -> ExpandedSystemEventCard(activity, onDismiss, IslandTokens.Red)
            ActivityType.BATTERY -> ExpandedBatteryCard(activity, onDismiss)
            ActivityType.FLASHLIGHT -> ExpandedFlashlightCard(activity, onDismiss)
            ActivityType.CLIPBOARD -> ExpandedClipboardCard(activity, accent, calibration.mindSpaceEnabled, onOpenUrl, onShareText, onCopyText, onSaveMindSpace, onDismiss)
            ActivityType.MINDSPACE -> ExpandedMindSpaceConfirmCard(activity)
            ActivityType.SPEED, ActivityType.PRIVACY, ActivityType.AUDIO_DEVICE,
            ActivityType.RINGER, ActivityType.VOLUME, ActivityType.CONNECTIVITY -> ExpandedSystemEventCard(activity, onDismiss, accent)
            ActivityType.ALERT -> ExpandedAlertCard(activity, accent, calibration.mindSpaceEnabled, onQuickReply, onMute1h, onCopyTracking, onSaveMindSpace, onDismiss, onOpenActivity)
        }

        // Top-right mini controls: Detach chip + Secondary Split switch chip
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (canDetach) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(IslandTokens.Fill)
                        .clickable(onClick = onDetach),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PushPin, contentDescription = "Pin floating chip", tint = IslandTokens.InkSecondary, modifier = Modifier.size(11.dp))
                }
            }
            if (calibration.showSecondaryChip && secondary != null && activity.type != ActivityType.CALL) {
                val secAccent = IslandTokens.accentFor(secondary, calibration.expandAccentMode)
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(secAccent.copy(alpha = 0.22f))
                        .clickable(onClick = onSecondaryTap),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(iconForActivity(secondary), contentDescription = "Switch to ${secondary.title}", tint = secAccent, modifier = Modifier.size(12.dp))
                }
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
    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ActivityArtworkBadge(activity = activity, size = 48.dp, cornerRadius = 24.dp, iconSize = 24.dp, modifier = Modifier.clickable(onClick = onOpen))
        Column(modifier = Modifier.weight(1f).clickable(onClick = onOpen), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (activity.isIncomingCall) activity.subtitle.ifBlank { "Incoming call" } else formatActivityTime(activity, nowMs),
                color = if (activity.isIncomingCall) IslandTokens.InkSecondary else IslandTokens.TalkGreen,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                style = tnumStyle(-0.2f),
                maxLines = 1,
            )
            Text(activity.title, color = IslandTokens.InkPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        RoundActionButton(Icons.Rounded.CallEnd, activity.declineLabel, IslandTokens.CallRed, Color.White, 46.dp, onDecline)
        if (activity.isIncomingCall) {
            RoundActionButton(Icons.Rounded.Call, activity.answerLabel, IslandTokens.CallGreen, Color.White, 46.dp, onAnswer)
        }
    }
}

@Composable
private fun ExpandedMediaCard(
    activity: IslandActivity,
    accent: Color,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrev: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenAudioOutput: () -> Unit,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
) {
    val duration = activity.durationMs.coerceAtLeast(0L)
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(activity.clampedProgress ?: 0f) }
    val displayFraction = if (dragging) dragFraction else (activity.clampedProgress ?: 0f)

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(modifier = Modifier.fillMaxWidth().padding(end = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActivityArtworkBadge(activity = activity, size = 50.dp, cornerRadius = 13.dp, iconSize = 24.dp, accentOverride = accent, modifier = Modifier.clickable(onClick = onOpen))
            Column(modifier = Modifier.weight(1f).clickable(onClick = onOpen), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(activity.title, color = IslandTokens.InkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(activity.subtitle.ifBlank { "Playing" }, color = IslandTokens.InkSecondary, fontSize = 12.sp, letterSpacing = (-0.1).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IslandLevelMeter(active = activity.isPlaying, color = accent, barCount = 5, barWidth = 3.dp, barGap = 2.dp, height = 18.dp)
        }

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(formatClockMs(if (dragging && duration > 0L) (dragFraction * duration).toLong() else activity.positionMs), color = IslandTokens.InkTertiary, fontSize = 10.sp, style = tnumStyle(0f))
            Slider(
                value = displayFraction.coerceIn(0f, 1f),
                onValueChange = {
                    dragging = true
                    dragFraction = it
                },
                onValueChangeFinished = {
                    if (duration > 0L) onSeek((dragFraction * duration).toLong())
                    dragging = false
                },
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = IslandTokens.Track),
                modifier = Modifier.weight(1f).height(22.dp),
            )
            Text(if (duration > 0L) formatClockMs(duration) else "--:--", color = IslandTokens.InkTertiary, fontSize = 10.sp, style = tnumStyle(0f))
        }

        HorizontalDivider(thickness = 1.dp, color = IslandTokens.DividerSubtle)

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            RoundActionButton(Icons.Rounded.Close, "Dismiss media", IslandTokens.Fill, IslandTokens.InkSecondary, 34.dp, onDismiss)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Icon(Icons.Rounded.SkipPrevious, "Previous", tint = IslandTokens.InkPrimary, modifier = Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onSkipPrev).padding(2.dp))
                RoundActionButton(if (activity.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (activity.isPlaying) "Pause" else "Play", accent, Color.Black, 42.dp, onPlayPause)
                Icon(Icons.Rounded.SkipNext, "Next", tint = IslandTokens.InkPrimary, modifier = Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onSkipNext).padding(2.dp))
            }
            RoundActionButton(Icons.Rounded.SpeakerGroup, "Audio output", IslandTokens.Fill, accent, 34.dp, onOpenAudioOutput)
        }
    }
}

@Composable
private fun ExpandedTimerCard(activity: IslandActivity, nowMs: Long, onDismiss: () -> Unit) {
    val progress = timerProgress(activity, nowMs)
    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        IslandProgressRing(progress = progress, color = IslandTokens.Orange, size = 54.dp, strokeWidth = 4.dp) {
            Icon(iconForActivity(ActivityType.TIMER), null, tint = IslandTokens.Orange, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(activity.title, color = IslandTokens.InkSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.1).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(formatActivityTime(activity, nowMs), color = IslandTokens.Orange, fontSize = 32.sp, fontWeight = FontWeight.Bold, style = tnumStyle(-0.8f), maxLines = 1)
        }
        RoundActionButton(Icons.Rounded.Close, "Dismiss timer", IslandTokens.Orange.copy(alpha = 0.22f), IslandTokens.Orange, 44.dp, onDismiss)
    }
}

@Composable
private fun ExpandedDeliveryCard(
    activity: IslandActivity,
    accent: Color,
    mindSpaceEnabled: Boolean,
    onSaveMindSpace: () -> Unit,
    onCopyTracking: () -> Unit,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
) {
    val progress = activity.clampedProgress ?: 0.65f
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(modifier = Modifier.fillMaxWidth().padding(end = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActivityArtworkBadge(activity = activity, size = 44.dp, cornerRadius = 14.dp, iconSize = 22.dp, accentOverride = accent, modifier = Modifier.clickable(onClick = onOpen))
            Column(modifier = Modifier.weight(1f).clickable(onClick = onOpen), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(activity.title, color = IslandTokens.InkPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(activity.subtitle.ifBlank { "On the way" }, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Medium, style = tnumStyle(-0.1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            RoundActionButton(Icons.Rounded.Close, "Dismiss delivery", IslandTokens.Fill, IslandTokens.InkSecondary, 32.dp, onDismiss)
        }
        IslandLinearProgress(progress = progress, color = accent, height = 5.dp, modifier = Modifier.fillMaxWidth())
        HorizontalDivider(thickness = 1.dp, color = IslandTokens.DividerSubtle)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!activity.trackingId.isNullOrBlank()) {
                MiniActionPill("Copy ${activity.trackingId.take(10)}", Icons.Rounded.ContentCopy, accent, onCopyTracking)
            } else {
                Text("${(progress * 100).toInt()}% complete", color = IslandTokens.InkTertiary, fontSize = 11.sp, style = tnumStyle(0f))
            }
            Spacer(modifier = Modifier.weight(1f))
            if (mindSpaceEnabled) {
                MiniActionPill("Save", Icons.Rounded.AutoAwesome, IslandTokens.Lagoon, onSaveMindSpace)
            }
        }
    }
}

@Composable
private fun ExpandedUpiCard(
    activity: IslandActivity,
    accent: Color,
    mindSpaceEnabled: Boolean,
    onSaveMindSpace: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActivityArtworkBadge(activity = activity, size = 46.dp, cornerRadius = 23.dp, iconSize = 24.dp, accentOverride = accent)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(activity.upiAmount ?: activity.title, color = accent, fontSize = 24.sp, fontWeight = FontWeight.Bold, style = tnumStyle(-0.6f), maxLines = 1)
                Text(activity.subtitle, color = IslandTokens.InkSecondary, fontSize = 12.sp, letterSpacing = (-0.1).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            RoundActionButton(Icons.Rounded.Close, "Dismiss UPI", IslandTokens.Fill, IslandTokens.InkSecondary, 34.dp, onDismiss)
        }
        if (mindSpaceEnabled) {
            HorizontalDivider(thickness = 1.dp, color = IslandTokens.DividerSubtle)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (activity.statusTag == "debit") "UPI Debit" else "UPI Credit",
                    color = IslandTokens.InkTertiary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.2.sp,
                )
                MiniActionPill("Save to Bills & Receipts", Icons.Rounded.AutoAwesome, IslandTokens.Lagoon, onSaveMindSpace)
            }
        }
    }
}

@Composable
private fun ExpandedMeetingCard(
    activity: IslandActivity,
    accent: Color,
    mindSpaceEnabled: Boolean,
    onJoin: () -> Unit,
    onSaveMindSpace: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(modifier = Modifier.fillMaxWidth().padding(end = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActivityArtworkBadge(activity = activity, size = 44.dp, cornerRadius = 14.dp, iconSize = 22.dp, accentOverride = accent)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(activity.title, color = IslandTokens.InkPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(activity.subtitle, color = IslandTokens.InkSecondary, fontSize = 12.sp, letterSpacing = (-0.1).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            RoundActionButton(Icons.Rounded.Close, "Dismiss meeting", IslandTokens.Fill, IslandTokens.InkSecondary, 32.dp, onDismiss)
        }
        HorizontalDivider(thickness = 1.dp, color = IslandTokens.DividerSubtle)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            MiniActionPill("Join Meeting", Icons.Rounded.VideoCall, accent, onJoin, filled = true)
            Spacer(modifier = Modifier.weight(1f))
            if (mindSpaceEnabled) {
                MiniActionPill("Save to Events", Icons.Rounded.AutoAwesome, IslandTokens.Lagoon, onSaveMindSpace)
            }
        }
    }
}

@Composable
private fun ExpandedClipboardCard(
    activity: IslandActivity,
    accent: Color,
    mindSpaceEnabled: Boolean,
    onOpenUrl: (String?) -> Unit,
    onShareText: (String?) -> Unit,
    onCopyText: (String, String) -> Unit,
    onSaveMindSpace: () -> Unit,
    onDismiss: () -> Unit,
) {
    val folder = MindSpaceBridge.suggestFolder(activity)
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActivityArtworkBadge(activity = activity, size = 40.dp, cornerRadius = 12.dp, iconSize = 20.dp, accentOverride = accent)
            Column(modifier = Modifier.weight(1f)) {
                Text(activity.title, color = IslandTokens.InkPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp, maxLines = 1)
                Text(activity.subtitle, color = IslandTokens.InkSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            RoundActionButton(Icons.Rounded.Close, "Dismiss", IslandTokens.Fill, IslandTokens.InkSecondary, 32.dp, onDismiss)
        }
        HorizontalDivider(thickness = 1.dp, color = IslandTokens.DividerSubtle)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!activity.url.isNullOrBlank()) {
                MiniActionPill("Open Link", Icons.Rounded.OpenInBrowser, accent, { onOpenUrl(activity.url) }, filled = true)
            }
            MiniActionPill("Share", Icons.Rounded.Share, IslandTokens.InkPrimary, { onShareText(activity.clipboardText) })
            MiniActionPill("Copy", Icons.Rounded.ContentCopy, IslandTokens.InkSecondary, { activity.clipboardText?.let { onCopyText(it, "Clipboard") } })
            if (mindSpaceEnabled) {
                MiniActionPill("Save → ${folder.substringBefore(" ")}", Icons.Rounded.AutoAwesome, IslandTokens.Lagoon, onSaveMindSpace)
            }
        }
    }
}

@Composable
private fun ExpandedMindSpaceConfirmCard(activity: IslandActivity) {
    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(IslandTokens.Lagoon.copy(alpha = 0.16f))
                .border(1.dp, IslandTokens.Lagoon.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = IslandTokens.Lagoon, modifier = Modifier.size(22.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(activity.title, color = IslandTokens.Lagoon, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp, maxLines = 1)
            Text(activity.subtitle, color = IslandTokens.InkSecondary, fontSize = 12.sp, maxLines = 1)
        }
    }
}

@Composable
private fun ExpandedRecordingCard(activity: IslandActivity, nowMs: Long, onStop: () -> Unit) {
    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(modifier = Modifier.size(46.dp).clip(CircleShape).background(IslandTokens.Red.copy(alpha = 0.20f)), contentAlignment = Alignment.Center) {
            RecordingPulseDot(size = 16.dp)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(activity.title, color = IslandTokens.InkPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(formatActivityTime(activity, nowMs), color = IslandTokens.Red, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, style = tnumStyle(-0.2f))
            }
            IslandLevelMeter(active = true, color = IslandTokens.Red, barCount = 12, barWidth = 3.dp, barGap = 3.dp, height = 18.dp)
        }
        RoundActionButton(Icons.Rounded.Stop, "Stop recording", IslandTokens.Red, Color.White, 44.dp, onStop)
    }
}

@Composable
private fun ExpandedAlertCard(
    activity: IslandActivity,
    accent: Color,
    mindSpaceEnabled: Boolean,
    onQuickReply: (String) -> Unit,
    onMute1h: () -> Unit,
    onCopyTracking: () -> Unit,
    onSaveMindSpace: () -> Unit,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(modifier = Modifier.fillMaxWidth().padding(end = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(13.dp))
                    .clickable(onClick = onOpen),
                contentAlignment = Alignment.Center,
            ) {
                Icon(iconForActivity(activity), contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f).clickable(onClick = onOpen), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(activity.title, color = IslandTokens.InkPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (activity.groupCount > 1) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.22f))
                                .border(1.dp, accent.copy(alpha = 0.38f), CircleShape)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        ) {
                            Text("+${activity.groupCount} msgs", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, style = tnumStyle(0f))
                        }
                    }
                }
                if (activity.subtitle.isNotBlank()) {
                    Text(activity.subtitle, color = IslandTokens.InkSecondary, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            RoundActionButton(Icons.Rounded.Close, "Dismiss alert", IslandTokens.Fill, IslandTokens.InkSecondary, 32.dp, onDismiss)
        }

        HorizontalDivider(thickness = 1.dp, color = IslandTokens.DividerSubtle)

        // Contextual Quick Replies, Tracking/PNR, Mute 1h, MindSpace Save
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            activity.quickReplies.forEach { reply ->
                MiniActionPill(reply, null, accent, { onQuickReply(reply) })
            }
            if (!activity.trackingId.isNullOrBlank()) {
                MiniActionPill("PNR ${activity.trackingId.take(10)}", Icons.Rounded.ContentCopy, IslandTokens.Lagoon, onCopyTracking)
            }
            if (activity.groupCount > 1) {
                MiniActionPill("Mute 1h", Icons.AutoMirrored.Rounded.VolumeOff, IslandTokens.Orange, onMute1h)
            }
            if (mindSpaceEnabled && (activity.url != null || activity.trackingId != null)) {
                MiniActionPill("Save", Icons.Rounded.AutoAwesome, IslandTokens.Lagoon, onSaveMindSpace)
            }
        }
    }
}

@Composable
private fun ExpandedOtpCard(activity: IslandActivity, onCopy: () -> Unit, onDismiss: () -> Unit) {
    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ActivityArtworkBadge(activity = activity, size = 46.dp, cornerRadius = 14.dp, iconSize = 22.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(activity.subtitle.ifBlank { "Verification code" }, color = IslandTokens.InkSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(activity.otpCode ?: activity.title, color = IslandTokens.Lagoon, fontSize = 26.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, style = tnumStyle(2f), maxLines = 1)
        }
        MiniActionPill("Copy", Icons.Rounded.ContentCopy, IslandTokens.Lagoon, onCopy, filled = true)
        RoundActionButton(Icons.Rounded.Close, "Dismiss OTP", IslandTokens.Fill, IslandTokens.InkSecondary, 34.dp, onDismiss)
    }
}

@Composable
private fun ExpandedBatteryCard(activity: IslandActivity, onDismiss: () -> Unit) {
    val accent = IslandTokens.accentFor(activity)
    val progress = activity.clampedProgress ?: 0.5f
    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        IslandProgressRing(progress = progress, color = accent, size = 54.dp, strokeWidth = 4.5.dp) {
            Icon(iconForActivity(activity), null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(activity.title, color = accent, fontSize = 26.sp, fontWeight = FontWeight.Bold, style = tnumStyle(-0.6f), maxLines = 1)
                Text(activity.subtitle, color = IslandTokens.InkSecondary, fontSize = 12.sp, style = tnumStyle(-0.1f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 3.dp))
            }
            IslandLinearProgress(progress = progress, color = accent, height = 5.dp, modifier = Modifier.fillMaxWidth())
        }
        RoundActionButton(Icons.Rounded.Close, "Dismiss battery", IslandTokens.Fill, IslandTokens.InkSecondary, 34.dp, onDismiss)
    }
}

@Composable
private fun ExpandedFlashlightCard(activity: IslandActivity, onTurnOff: () -> Unit) {
    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ActivityArtworkBadge(activity = activity, size = 46.dp, cornerRadius = 23.dp, iconSize = 22.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(activity.title, color = IslandTokens.Yellow, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp, maxLines = 1)
            Text(activity.subtitle.ifBlank { "Rear torch active" }, color = IslandTokens.InkSecondary, fontSize = 13.sp, maxLines = 1)
        }
        MiniActionPill("Off", Icons.Rounded.PowerSettingsNew, IslandTokens.Yellow, onTurnOff, filled = true)
    }
}

@Composable
private fun ExpandedSystemEventCard(
    activity: IslandActivity,
    onDismiss: () -> Unit,
    accentOverride: Color? = null,
) {
    val accent = accentOverride ?: IslandTokens.accentFor(activity)
    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ActivityArtworkBadge(activity = activity, size = 46.dp, cornerRadius = 23.dp, iconSize = 22.dp, accentOverride = accentOverride)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(activity.title, color = IslandTokens.InkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, style = tnumStyle(-0.2f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (activity.type == ActivityType.VOLUME && activity.clampedProgress != null) {
                IslandLinearProgress(progress = activity.clampedProgress ?: 0f, color = accent, height = 5.dp, modifier = Modifier.fillMaxWidth())
            } else if (!activity.telemetryText.isNullOrBlank()) {
                Text(activity.telemetryText, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium, style = tnumStyle(-0.1f), maxLines = 1)
            } else if (activity.subtitle.isNotBlank()) {
                Text(activity.subtitle, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium, style = tnumStyle(-0.1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        RoundActionButton(Icons.Rounded.Close, "Dismiss", IslandTokens.Fill, IslandTokens.InkSecondary, 34.dp, onDismiss)
    }
}

@Composable
private fun ExpandedNavigationCard(
    activity: IslandActivity,
    accent: Color,
    mindSpaceEnabled: Boolean,
    onSaveMindSpace: () -> Unit,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().clickable(onClick = onOpen), verticalArrangement = Arrangement.SpaceBetween) {
        Row(modifier = Modifier.fillMaxWidth().padding(end = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                Icon(iconForActivity(activity), contentDescription = activity.statusTag ?: "Navigation", tint = accent, modifier = Modifier.size(28.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(activity.title, color = IslandTokens.InkPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, style = tnumStyle(-0.3f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (activity.subtitle.isNotBlank()) {
                    Text(activity.subtitle, color = IslandTokens.InkSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            RoundActionButton(Icons.Rounded.Close, "Dismiss navigation", IslandTokens.Fill, IslandTokens.InkSecondary, 34.dp, onDismiss)
        }
        HorizontalDivider(thickness = 1.dp, color = IslandTokens.DividerSubtle)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            MiniActionPill(activity.navEta ?: activity.navDistance ?: "Live route", Icons.AutoMirrored.Rounded.OpenInNew, accent, onOpen)
            if (mindSpaceEnabled) {
                MiniActionPill("Save to Travel", Icons.Rounded.AutoAwesome, IslandTokens.Lagoon, onSaveMindSpace)
            }
        }
    }
}

@Composable
private fun MiniActionPill(
    label: String,
    icon: ImageVector?,
    accent: Color,
    onClick: () -> Unit,
    filled: Boolean = false,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (filled) accent else accent.copy(alpha = 0.16f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = label, tint = if (filled) Color.Black else accent, modifier = Modifier.size(13.dp))
        }
        Text(label, color = if (filled) Color.Black else accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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
        modifier = Modifier.size(size).clip(CircleShape).background(background).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = iconTint, modifier = Modifier.size(size * 0.50f))
    }
}
