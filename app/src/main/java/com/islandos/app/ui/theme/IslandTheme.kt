package com.islandos.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.islandos.app.model.ActivityType

/**
 * Design tokens ported directly from `polishedsh/islandcn` (`components/islandcn/theme.ts`).
 */
object IslandTokens {
    val OledBlack = Color(0xFF000000)
    val SurfaceCard = Color(0xFF0B0B0D)
    val SurfaceElevated = Color(0xFF141417)
    val FrostedBorder = Color.White.copy(alpha = 0.12f)
    val FrostedBorderStrong = Color.White.copy(alpha = 0.20f)
    val DividerSubtle = Color.White.copy(alpha = 0.08f)
    const val TabularNumerals = "tnum"

    // Accents tuned for AA contrast on pure OLED black
    val Lagoon = Color(0xFF46F0C6)
    val Green = Color(0xFF32D74B)
    val TalkGreen = Color(0xFF76FB73)
    val CallGreen = Color(0xFF31D259)
    val CallRed = Color(0xFFFE4345)
    val Red = Color(0xFFFF453A)
    val Orange = Color(0xFFFF9F0A)
    val Yellow = Color(0xFFFFD60A)
    val Blue = Color(0xFF0A84FF)
    val Sky = Color(0xFF64D2FF)
    val Pink = Color(0xFFFF375F)
    val Purple = Color(0xFFBF5AF2)

    // Neutral inks
    val InkPrimary = Color(0xFFFFFFFF)
    val InkSecondary = Color(0xFFEBEBF5).copy(alpha = 0.62f)
    val InkTertiary = Color(0xFFEBEBF5).copy(alpha = 0.36f)
    val Track = Color.White.copy(alpha = 0.16f)
    val Fill = Color.White.copy(alpha = 0.14f)
    val FillPressed = Color.White.copy(alpha = 0.24f)

    fun accentFor(type: ActivityType): Color = when (type) {
        ActivityType.CALL -> TalkGreen
        ActivityType.TIMER -> Orange
        ActivityType.RECORDING -> Red
        ActivityType.OTP -> Lagoon
        ActivityType.UPI -> Color(0xFF10B981)
        ActivityType.MEETING -> Blue
        ActivityType.THERMAL -> Red
        ActivityType.BATTERY -> Green
        ActivityType.AUDIO_DEVICE -> Sky
        ActivityType.RINGER -> Red
        ActivityType.VOLUME -> Blue
        ActivityType.FLASHLIGHT -> Yellow
        ActivityType.CONNECTIVITY -> Orange
        ActivityType.NAVIGATION -> Blue
        ActivityType.SPEED -> Sky
        ActivityType.CLIPBOARD -> Purple
        ActivityType.MINDSPACE -> Lagoon
        ActivityType.PRIVACY -> Green
        ActivityType.MEDIA -> Pink
        ActivityType.DELIVERY -> Lagoon
        ActivityType.ALERT -> Sky
    }

    fun accentFor(activity: com.islandos.app.model.IslandActivity): Color {
        if (activity.type == ActivityType.MEDIA && activity.accentColorArgb != null) {
            return Color(activity.accentColorArgb)
        }
        return when (activity.type) {
            ActivityType.BATTERY -> when (activity.statusTag) {
                "low" -> Red
                "unplugged" -> InkSecondary
                else -> Green
            }
            ActivityType.UPI -> if (activity.statusTag == "debit") Color(0xFFF59E0B) else Color(0xFF10B981)
            ActivityType.PRIVACY -> if (activity.statusTag == "mic") Green else Orange
            ActivityType.AUDIO_DEVICE -> if (activity.statusTag == "disconnected") InkSecondary else Sky
            ActivityType.RINGER -> when (activity.statusTag) {
                "silent" -> Red
                "vibrate" -> Orange
                else -> Green
            }
            ActivityType.CONNECTIVITY -> when (activity.statusTag) {
                "offline" -> Red
                "online" -> Green
                else -> Orange
            }
            ActivityType.NAVIGATION -> if (activity.statusTag == "arrive") Green else Blue
            ActivityType.VOLUME -> if (activity.statusTag == "muted") Red else Blue
            else -> accentFor(activity.type)
        }
    }

    fun accentFor(
        activity: com.islandos.app.model.IslandActivity,
        mode: com.islandos.app.model.ExpandAccentMode,
    ): Color = when (mode) {
        com.islandos.app.model.ExpandAccentMode.DYNAMIC -> accentFor(activity)
        com.islandos.app.model.ExpandAccentMode.LAGOON -> Lagoon
        com.islandos.app.model.ExpandAccentMode.MONOCHROME -> InkPrimary
    }
}

private val DarkColorScheme = darkColorScheme(
    primary = IslandTokens.Lagoon,
    onPrimary = Color.Black,
    secondary = IslandTokens.Blue,
    onSecondary = Color.White,
    tertiary = IslandTokens.Orange,
    background = IslandTokens.OledBlack,
    onBackground = IslandTokens.InkPrimary,
    surface = IslandTokens.SurfaceCard,
    onSurface = IslandTokens.InkPrimary,
    surfaceVariant = IslandTokens.SurfaceElevated,
    onSurfaceVariant = IslandTokens.InkSecondary,
    outline = IslandTokens.FrostedBorder,
    error = IslandTokens.Red,
    onError = Color.White,
)

private val IslandTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.5).sp,
        color = IslandTokens.InkPrimary,
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        color = IslandTokens.InkPrimary,
    ),
    titleSmall = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = IslandTokens.InkPrimary,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        color = IslandTokens.InkSecondary,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
        color = IslandTokens.InkSecondary,
    ),
)

@Composable
fun DynamicIslandTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = IslandTypography,
        content = content,
    )
}
