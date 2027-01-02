package com.islandos.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.ForkRight
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Merge
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.RoundaboutRight
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Straight
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.islandos.app.model.ActivityType
import com.islandos.app.model.IslandActivity
import com.islandos.app.ui.theme.IslandTokens
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Animated equalizer level meter ported from `islandcn/level-meter.tsx`.
 * Bars pulse rhythmically while [active] and settle softly when paused.
 */
@Composable
fun IslandLevelMeter(
    active: Boolean,
    color: Color = IslandTokens.Pink,
    barCount: Int = 4,
    barWidth: Dp = 2.5.dp,
    barGap: Dp = 2.dp,
    height: Dp = 15.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "island_level_meter")
    val barEnvelopes = remember(barCount) {
        listOf(0.58f, 1.0f, 0.78f, 0.92f, 0.65f, 0.88f, 0.52f)
    }
    val durations = remember(barCount) {
        listOf(520, 410, 610, 470, 560, 430, 590)
    }

    val heights = List(barCount) { index ->
        val peak = barEnvelopes[index % barEnvelopes.size]
        val dur = durations[index % durations.size]
        val anim by transition.animateFloat(
            initialValue = (peak * 0.28f).coerceAtLeast(0.18f),
            targetValue = peak,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = dur, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eq_bar_$index",
        )
        if (active) anim else 0.22f
    }

    Row(
        modifier = modifier.height(height),
        horizontalArrangement = Arrangement.spacedBy(barGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        heights.forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height(height * fraction)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

/**
 * Circular progress ring ported from `islandcn/progress-ring.tsx` and `countdown-ring.tsx`.
 */
@Composable
fun IslandProgressRing(
    progress: Float,
    color: Color,
    size: Dp = 20.dp,
    strokeWidth: Dp = 2.5.dp,
    trackColor: Color = IslandTokens.Track,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {},
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            if (clamped > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * clamped,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}

/**
 * Sleek rounded linear progress bar for Expanded Media / Delivery cards.
 */
@Composable
fun IslandLinearProgress(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 4.dp,
    trackColor: Color = IslandTokens.Track,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Canvas(
        modifier = modifier
            .height(height),
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = trackColor,
            size = size,
            cornerRadius = radius,
        )
        val fillW = (size.width * clamped).coerceAtLeast(if (clamped > 0f) size.height else 0f)
        if (fillW > 0f) {
            drawRoundRect(
                color = color,
                size = Size(fillW, size.height),
                cornerRadius = radius,
            )
        }
    }
}

/**
 * Pulsing dot used for active voice/screen recordings.
 */
@Composable
fun RecordingPulseDot(
    size: Dp = 8.dp,
    color: Color = IslandTokens.Red,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "rec_pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "rec_pulse_alpha",
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = alpha)),
    )
}

/**
 * Live ticking clock state returning epoch milliseconds every [intervalMs].
 */
@Composable
fun rememberNowMs(intervalMs: Long = 250L): State<Long> {
    val nowState = remember(intervalMs) {
        androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis())
    }
    androidx.compose.runtime.LaunchedEffect(intervalMs) {
        while (true) {
            nowState.longValue = System.currentTimeMillis()
            delay(intervalMs)
        }
    }
    return nowState
}

/**
 * Computes normalized timer/chronometer progress (draining from 1 -> 0 for countdowns).
 */
fun timerProgress(activity: IslandActivity, nowMs: Long): Float {
    activity.clampedProgress?.let { return it }
    val endMs = activity.chronometerEndTime ?: return 0.65f
    if (!activity.isCountDown) return 1f
    val total = (endMs - activity.startedAtMs).coerceAtLeast(1_000L).toFloat()
    val remaining = (endMs - nowMs).coerceAtLeast(0L).toFloat()
    return (remaining / total).coerceIn(0f, 1f)
}

/**
 * Formats an activity's live countdown or elapsed timer into `MM:SS` or `H:MM:SS`.
 */
fun formatActivityTime(activity: IslandActivity, nowMs: Long): String {
    val endMs = activity.chronometerEndTime
    val deltaMs = when {
        activity.type == ActivityType.CALL && !activity.isIncomingCall -> nowMs - activity.startedAtMs
        activity.type == ActivityType.RECORDING -> nowMs - activity.startedAtMs
        endMs != null && activity.isCountDown -> (endMs - nowMs).coerceAtLeast(0L)
        endMs != null -> abs(nowMs - endMs)
        else -> nowMs - activity.startedAtMs
    }
    return formatClockMs(deltaMs)
}

fun formatClockMs(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

fun iconForActivity(type: ActivityType): ImageVector = when (type) {
    ActivityType.CALL -> Icons.Rounded.Call
    ActivityType.TIMER -> Icons.Rounded.Timer
    ActivityType.RECORDING -> Icons.Rounded.Mic
    ActivityType.OTP -> Icons.Rounded.Key
    ActivityType.UPI -> Icons.Rounded.CurrencyRupee
    ActivityType.MEETING -> Icons.Rounded.VideoCall
    ActivityType.THERMAL -> Icons.Rounded.Thermostat
    ActivityType.BATTERY -> Icons.Rounded.BatteryChargingFull
    ActivityType.AUDIO_DEVICE -> Icons.Rounded.Headphones
    ActivityType.RINGER -> Icons.Rounded.NotificationsOff
    ActivityType.VOLUME -> Icons.AutoMirrored.Rounded.VolumeUp
    ActivityType.FLASHLIGHT -> Icons.Rounded.FlashlightOn
    ActivityType.CONNECTIVITY -> Icons.Rounded.AirplanemodeActive
    ActivityType.NAVIGATION -> Icons.Rounded.Navigation
    ActivityType.SPEED -> Icons.Rounded.Speed
    ActivityType.CLIPBOARD -> Icons.Rounded.ContentPaste
    ActivityType.MINDSPACE -> Icons.Rounded.AutoAwesome
    ActivityType.PRIVACY -> Icons.Rounded.FiberManualRecord
    ActivityType.MEDIA -> Icons.Rounded.MusicNote
    ActivityType.DELIVERY -> Icons.Rounded.LocalShipping
    ActivityType.ALERT -> Icons.Rounded.Notifications
}

fun iconForActivity(activity: IslandActivity): ImageVector = when (activity.type) {
    ActivityType.BATTERY -> when (activity.statusTag) {
        "low" -> Icons.Rounded.BatteryAlert
        "full" -> Icons.Rounded.BatteryFull
        "unplugged" -> Icons.Rounded.BatteryStd
        else -> Icons.Rounded.BatteryChargingFull
    }
    ActivityType.AUDIO_DEVICE -> {
        val isHeadphones = activity.title.contains("Headphone", ignoreCase = true)
        when {
            isHeadphones -> Icons.Rounded.Headphones
            activity.statusTag == "disconnected" -> Icons.Rounded.BluetoothDisabled
            else -> Icons.Rounded.Bluetooth
        }
    }
    ActivityType.RINGER -> when (activity.statusTag) {
        "silent" -> Icons.Rounded.NotificationsOff
        "vibrate" -> Icons.Rounded.Vibration
        else -> Icons.Rounded.NotificationsActive
    }
    ActivityType.VOLUME -> if (activity.statusTag == "muted") {
        Icons.AutoMirrored.Rounded.VolumeOff
    } else {
        Icons.AutoMirrored.Rounded.VolumeUp
    }
    ActivityType.CONNECTIVITY -> when (activity.statusTag) {
        "offline" -> Icons.Rounded.WifiOff
        "online" -> Icons.Rounded.Wifi
        else -> Icons.Rounded.AirplanemodeActive
    }
    ActivityType.NAVIGATION -> when (activity.statusTag) {
        "turn_left" -> Icons.Rounded.TurnLeft
        "turn_right" -> Icons.Rounded.TurnRight
        "slight_left" -> Icons.Rounded.TurnSlightLeft
        "slight_right" -> Icons.Rounded.TurnSlightRight
        "uturn" -> Icons.Rounded.UTurnLeft
        "roundabout" -> Icons.Rounded.RoundaboutRight
        "merge" -> Icons.Rounded.Merge
        "exit" -> Icons.Rounded.ForkRight
        "arrive" -> Icons.Rounded.Flag
        else -> Icons.Rounded.Straight
    }
    else -> iconForActivity(activity.type)
}

/**
 * Leading badge or album artwork thumbnail for Compact / Split / Expanded views.
 */
@Composable
fun ActivityArtworkBadge(
    activity: IslandActivity,
    size: Dp,
    cornerRadius: Dp = size / 2,
    iconSize: Dp = size * 0.56f,
    modifier: Modifier = Modifier,
    accentOverride: Color? = null,
) {
    val accent = accentOverride ?: IslandTokens.accentFor(activity)
    val shape = RoundedCornerShape(cornerRadius)
    val bitmap = activity.artwork

    if (bitmap != null && !bitmap.isRecycled) {
        val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
        Image(
            bitmap = imageBitmap,
            contentDescription = activity.title,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(accent.copy(alpha = 0.20f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = iconForActivity(activity),
                contentDescription = activity.type.name,
                tint = accent,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
