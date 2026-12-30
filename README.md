# DynamicIslandOS

System-wide Dynamic Island for Android in Kotlin + Jetpack Compose, inspired by [`polishedsh/islandcn`](https://github.com/polishedsh/islandcn) (MIT).

## Features
- **4-state presentation engine:** `Idle`, `Compact`, `Split` (primary pill + detached circular bubble), and `Expanded` card
- **Spring physics:** `spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)` container morphing with `AnimatedContent` crossfade
- **OLED aesthetic:** pure `#000000` with subtle `Color.White.copy(alpha = 0.12f)` frosted borders and `islandcn` color tokens
- **System-wide overlay:** dynamic `WindowManager.LayoutParams` touch-through resizing, delayed shrink (no clipping), outside-tap collapse, and real-time cutout calibration (`DataStore`)
- **Live activities:** `MediaSessionManager` now-playing controls (play/pause/skip + artwork + equalizer) and `NotificationListenerService` parsing for calls, timers, deliveries/progress, recordings, and high-priority alerts
- **Hardened for Vivo OriginOS 6:** `specialUse` foreground service, `START_STICKY`, `stopWithTask="false"`, `BootCompletedReceiver`, and unrestricted battery shortcut

## Build & Install
1. Open this folder in Android Studio (or run `gradle :app:assembleDebug` with Android SDK 35 & JDK 17/21).
2. Install `app/build/outputs/apk/debug/app-debug.apk` on your phone (Android 8.0+, API 26–35).
3. Inside the app, tap **Grant** for:
   - Display Over Other Apps
   - Notification Access
   - Unrestricted Battery
4. Toggle **System-Wide Overlay** ON and calibrate `X Offset`, `Y Offset`, `Width`, and `Height` to your camera cutout.
5. *(Vivo OriginOS 6)* Enable **Autostart**, allow **High background power usage**, and lock **DynamicIslandOS** in Recents.
