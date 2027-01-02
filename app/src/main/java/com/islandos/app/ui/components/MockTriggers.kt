package com.islandos.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.islandos.app.bridge.MindSpaceBridge
import com.islandos.app.data.IslandStateRepository
import com.islandos.app.model.ActivityType
import com.islandos.app.model.IslandActivity
import com.islandos.app.model.RippleKind
import com.islandos.app.ui.theme.IslandTokens

private data class MockTriggerSpec(
    val label: String,
    val icon: ImageVector,
    val accent: Color,
    val action: () -> Unit,
)

/**
 * Searchable grid of all DynamicIslandOS mock event triggers extracted from `MainActivity.kt`.
 */
@Composable
fun MockTriggersCard(
    defaultMindSpaceFolder: String,
    searchQuery: String,
) {
    val allTriggers = listOf(
        MockTriggerSpec("UPI", Icons.Rounded.CurrencyRupee, Color(0xFF10B981)) { pushMockUpi() },
        MockTriggerSpec("MEET", Icons.Rounded.VideoCall, IslandTokens.Blue) { pushMockMeeting() },
        MockTriggerSpec("GROUPED MSG", Icons.Rounded.Forum, IslandTokens.Sky) { pushMockGroupedMessage() },
        MockTriggerSpec("THERMAL", Icons.Rounded.Thermostat, IslandTokens.Red) { pushMockThermal() },
        MockTriggerSpec("DOWNLOAD", Icons.Rounded.Download, IslandTokens.Lagoon) { pushMockDownload() },
        MockTriggerSpec("SPEED", Icons.Rounded.Speed, IslandTokens.Sky) { pushMockSpeed() },
        MockTriggerSpec("MINDSPACE", Icons.Rounded.AutoAwesome, IslandTokens.Lagoon) {
            MindSpaceBridge.showSavedConfirmation(defaultMindSpaceFolder)
        },
        MockTriggerSpec("NAV", Icons.Rounded.Navigation, IslandTokens.Blue) { pushMockNavigation() },
        MockTriggerSpec("MEDIA", Icons.Rounded.MusicNote, IslandTokens.Pink) { pushMockMedia() },
        MockTriggerSpec("TIMER", Icons.Rounded.Timer, IslandTokens.Orange) { pushMockTimer() },
        MockTriggerSpec("CALL", Icons.Rounded.Call, IslandTokens.CallGreen) { pushMockCall() },
        MockTriggerSpec("SPLIT", Icons.Rounded.Splitscreen, IslandTokens.Purple) { pushMockSplit() },
        MockTriggerSpec("CHARGE", Icons.Rounded.BatteryChargingFull, IslandTokens.Green) { pushMockBattery() },
        MockTriggerSpec("OTP", Icons.Rounded.Key, IslandTokens.Lagoon) { pushMockOtp() },
        MockTriggerSpec("BT AUDIO", Icons.Rounded.Bluetooth, IslandTokens.Sky) { pushMockBluetooth() },
        MockTriggerSpec("SILENT", Icons.Rounded.NotificationsOff, IslandTokens.Red) { pushMockRinger() },
        MockTriggerSpec("TORCH", Icons.Rounded.FlashlightOn, IslandTokens.Yellow) { pushMockFlashlight() },
        MockTriggerSpec("DELIVERY", Icons.Rounded.LocalShipping, IslandTokens.Lagoon) { pushMockDelivery() },
        MockTriggerSpec("AIRPLANE", Icons.Rounded.AirplanemodeActive, IslandTokens.Orange) { pushMockAirplane() },
        MockTriggerSpec("REC", Icons.Rounded.Mic, IslandTokens.Red) { pushMockRecording() },
    )

    val filtered = if (searchQuery.isBlank()) {
        allTriggers
    } else {
        allTriggers.filter { it.label.contains(searchQuery, ignoreCase = true) }
    }

    FrostedCard(contentPadding = 12.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            filtered.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pair.forEach { spec ->
                        HapticTriggerButton(
                            label = spec.label,
                            icon = spec.icon,
                            accent = spec.accent,
                            modifier = Modifier.weight(1f),
                            onClick = spec.action,
                        )
                    }
                    if (pair.size == 1) {
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HapticTriggerButton(
                    label = "EXPAND / COLLAPSE",
                    icon = Icons.Rounded.OpenInFull,
                    accent = IslandTokens.Sky,
                    modifier = Modifier.weight(1.3f),
                ) { IslandStateRepository.toggleExpand() }
                HapticTriggerButton(
                    label = "CLEAR",
                    icon = Icons.Rounded.ClearAll,
                    accent = IslandTokens.InkSecondary,
                    modifier = Modifier.weight(0.7f),
                ) { IslandStateRepository.clearAll() }
            }
        }
    }
}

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
