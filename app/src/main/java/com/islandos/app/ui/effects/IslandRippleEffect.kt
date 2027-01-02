package com.islandos.app.ui.effects

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import com.islandos.app.model.ActivityType
import com.islandos.app.model.RippleKind
import com.islandos.app.model.RippleStyle
import com.islandos.app.model.RippleTrigger
import com.islandos.app.ui.theme.IslandTokens
import kotlinx.coroutines.delay

/**
 * Lightweight 120Hz radial energy ripple & breathing border aura rendered using
 * pure Compose [Canvas] + [Animatable] (zero heavy shaders).
 */
@Composable
fun IslandRippleOverlay(
    trigger: RippleTrigger,
    rippleEnabled: Boolean,
    rippleStyle: RippleStyle,
    activeType: ActivityType?,
    cornerRadius: Dp,
    dimFactor: Float,
    modifier: Modifier = Modifier,
    onActiveChange: (Boolean) -> Unit = {},
) {
    val view = LocalView.current
    val progress = remember { Animatable(1f) }
    val activeKind = remember { mutableStateOf(RippleKind.NONE) }

    LaunchedEffect(trigger.id, rippleEnabled) {
        if (!rippleEnabled || trigger.id == 0L || trigger.kind == RippleKind.NONE) {
            onActiveChange(false)
            return@LaunchedEffect
        }
        activeKind.value = trigger.kind
        val haptic = when (trigger.kind) {
            RippleKind.CHARGING, RippleKind.UPI_CREDIT, RippleKind.MINDSPACE_SAVED ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.CLOCK_TICK
                }
            RippleKind.UPI_DEBIT ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.REJECT
                } else {
                    HapticFeedbackConstants.LONG_PRESS
                }
            else -> HapticFeedbackConstants.CLOCK_TICK
        }
        runCatching { view.performHapticFeedback(haptic) }
        onActiveChange(true)
        progress.snapTo(0f)
        val duration = when (rippleStyle) {
            RippleStyle.WAVE -> 650
            RippleStyle.PULSE -> 520
            RippleStyle.MINIMAL -> 380
        }
        try {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing),
            )
        } finally {
            onActiveChange(false)
        }
    }

    val auraTransition = rememberInfiniteTransition(label = "island_aura")
    val auraAlpha by auraTransition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.48f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "aura_alpha",
    )

    val breathingColor = when (activeType) {
        ActivityType.RECORDING -> IslandTokens.Red
        ActivityType.TIMER -> IslandTokens.Orange
        ActivityType.CALL -> IslandTokens.TalkGreen
        else -> null
    }

    Canvas(modifier = modifier) {
        val cornerPx = cornerRadius.toPx()

        // Slow breathing aura ring for active recording / timer / call pills
        if (breathingColor != null && rippleEnabled) {
            val strokeW = if (rippleStyle == RippleStyle.MINIMAL) 1.5f else 3f
            drawRoundRect(
                color = breathingColor.copy(alpha = auraAlpha * dimFactor),
                topLeft = Offset(strokeW / 2f, strokeW / 2f),
                size = Size(size.width - strokeW, size.height - strokeW),
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = strokeW),
            )
        }

        // One-shot radial energy wave / pulse ring
        val p = progress.value
        val kind = activeKind.value
        if (rippleEnabled && kind != RippleKind.NONE && p < 1f) {
            val rippleColor = when (kind) {
                RippleKind.CHARGING -> IslandTokens.Green
                RippleKind.UPI_CREDIT -> Color(0xFF10B981)
                RippleKind.UPI_DEBIT -> IslandTokens.Orange
                RippleKind.MINDSPACE_SAVED -> IslandTokens.Lagoon
                RippleKind.ACTION -> Color.White
                RippleKind.NONE -> Color.Transparent
            }
            val fade = (1f - p) * dimFactor
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = (size.width.coerceAtLeast(size.height) * 0.65f)

            when (rippleStyle) {
                RippleStyle.WAVE -> {
                    drawCircle(
                        color = rippleColor.copy(alpha = 0.22f * fade),
                        radius = maxRadius * p,
                        center = center,
                    )
                    drawCircle(
                        color = rippleColor.copy(alpha = 0.72f * fade),
                        radius = maxRadius * p,
                        center = center,
                        style = Stroke(width = (6f * (1f - p)).coerceAtLeast(1.5f)),
                    )
                }

                RippleStyle.PULSE -> {
                    val inset = (1f - p) * 2f
                    drawRoundRect(
                        color = rippleColor.copy(alpha = 0.20f * fade),
                        size = size,
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                    )
                    drawRoundRect(
                        color = rippleColor.copy(alpha = 0.80f * fade),
                        topLeft = Offset(inset, inset),
                        size = Size((size.width - inset * 2f).coerceAtLeast(0f), (size.height - inset * 2f).coerceAtLeast(0f)),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(width = 4f * (1f - p * 0.5f)),
                    )
                }

                RippleStyle.MINIMAL -> {
                    drawRoundRect(
                        color = rippleColor.copy(alpha = 0.60f * fade),
                        size = size,
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(width = 2.5f),
                    )
                }
            }
        }
    }
}

/**
 * OLED burn-in protection shifting the idle pill by 1–2 px every 3 minutes.
 */
@Composable
fun rememberBurnInOffset(enabled: Boolean): State<IntOffset> {
    val state = remember { mutableStateOf(IntOffset.Zero) }
    val pattern = remember {
        listOf(
            IntOffset(0, 0),
            IntOffset(1, 0),
            IntOffset(2, 1),
            IntOffset(1, 1),
            IntOffset(0, 1),
            IntOffset(-1, 1),
            IntOffset(-2, 0),
            IntOffset(-1, 0),
        )
    }
    LaunchedEffect(enabled) {
        if (!enabled) {
            state.value = IntOffset.Zero
            return@LaunchedEffect
        }
        var step = 0
        while (true) {
            state.value = pattern[step % pattern.size]
            step += 1
            delay(180_000L)
        }
    }
    return state
}

/**
 * Smart auto-dimming helper returning a border/ripple multiplier (0.40f–1.0f) based
 * on the current system screen brightness.
 */
@Composable
fun rememberAutoDimFactor(enabled: Boolean, sleepActive: Boolean): State<Float> {
    val context = LocalContext.current
    val factor = remember { mutableFloatStateOf(1f) }
    LaunchedEffect(enabled, sleepActive) {
        if (sleepActive) {
            factor.floatValue = 0.38f
            return@LaunchedEffect
        }
        if (!enabled) {
            factor.floatValue = 1f
            return@LaunchedEffect
        }
        while (true) {
            val raw = runCatching {
                Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            }.getOrDefault(128)
            factor.floatValue = when {
                raw < 30 -> 0.42f
                raw < 75 -> 0.65f
                raw < 140 -> 0.85f
                else -> 1f
            }
            delay(15_000L)
        }
    }
    return factor
}

/**
 * Applies a subtle Android 12+ `RenderEffect` frosted backdrop blur layer when enabled.
 */
fun Modifier.frostedBackdrop(enabled: Boolean, blurRadiusPx: Float = 26f): Modifier =
    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.graphicsLayer {
            renderEffect = RenderEffect
                .createBlurEffect(blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        }
    } else {
        this
    }

/**
 * GPU-accelerated Android 12+ (API 31+) content blur used during `AnimatedContent`
 * crossfades so entering/exiting glyphs melt in organically without relayout.
 */
fun Modifier.liquidContentBlur(radiusProvider: () -> Dp): Modifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.graphicsLayer {
            val radiusPx = radiusProvider().toPx()
            renderEffect = if (radiusPx > 0.25f) {
                RenderEffect
                    .createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
                    .asComposeRenderEffect()
            } else {
                null
            }
        }
    } else {
        this
    }
