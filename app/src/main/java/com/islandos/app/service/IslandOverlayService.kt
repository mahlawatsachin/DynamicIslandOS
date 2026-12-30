package com.islandos.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.islandos.app.R
import com.islandos.app.data.CalibrationStore
import com.islandos.app.data.IslandStateRepository
import com.islandos.app.model.CalibrationSettings
import com.islandos.app.model.IslandState
import com.islandos.app.model.PillTapAction
import com.islandos.app.ui.MainActivity
import com.islandos.app.ui.components.DynamicIslandComposable
import com.islandos.app.ui.components.IslandDimensions
import com.islandos.app.ui.theme.DynamicIslandTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Core system-wide overlay engine hosting a Jetpack Compose Dynamic Island directly inside
 * [WindowManager] with dynamic touch-through window resizing and Vivo OriginOS 6 hardening.
 */
class IslandOverlayService : LifecycleService() {

    private lateinit var windowManager: WindowManager
    private lateinit var calibrationStore: CalibrationStore
    private lateinit var serviceLifecycleOwner: ServiceLifecycleOwner

    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var latestCalibration: CalibrationSettings = CalibrationSettings.DEFAULT
    private var latestState: IslandState = IslandState.Idle
    private var shrinkJob: Job? = null
    private lateinit var systemEventMonitor: SystemEventMonitor

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        calibrationStore = CalibrationStore(applicationContext)
        systemEventMonitor = SystemEventMonitor(applicationContext)
        serviceLifecycleOwner = ServiceLifecycleOwner()
        serviceLifecycleOwner.onCreate()

        if (!startAsForeground()) {
            _isRunning.value = false
            stopSelf()
            return
        }

        val canOverlay = runCatching { Settings.canDrawOverlays(this) }.getOrDefault(false)
        if (!canOverlay) {
            _isRunning.value = false
            stopSelf()
            return
        }

        attachOverlayView()
        serviceLifecycleOwner.onStart()
        systemEventMonitor.start(latestCalibration)
        _isRunning.value = true

        // Keep window bounds, cutout calibration, and event toggles synchronized in real time.
        lifecycleScope.launch {
            combine(
                IslandStateRepository.state,
                calibrationStore.settings,
            ) { state, calibration ->
                state to calibration
            }.collect { (state, calibration) ->
                val stateChanged = state != latestState
                latestState = state
                latestCalibration = calibration
                systemEventMonitor.updateSettings(calibration)
                applyWindowBounds(state = state, calibration = calibration, animateShrink = stateChanged)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyWindowBounds(
            state = latestState,
            calibration = latestCalibration,
            animateShrink = false,
        )
    }

    override fun onDestroy() {
        shrinkJob?.cancel()
        if (::systemEventMonitor.isInitialized) {
            systemEventMonitor.stop()
        }
        detachOverlayView()
        serviceLifecycleOwner.onStop()
        serviceLifecycleOwner.onDestroy()
        _isRunning.value = false
        super.onDestroy()
    }

    private fun startAsForeground(): Boolean = runCatching {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.overlay_channel_name),
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = getString(R.string.overlay_channel_description)
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_SECRET
        }
        manager.createNotificationChannel(channel)

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_island)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        true
    }.getOrDefault(false)

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOverlayView() {
        if (overlayView != null) return

        val initialSize = computeTargetWindowSizePx(latestState, latestCalibration)
        val params = WindowManager.LayoutParams(
            initialSize.first,
            initialSize.second,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = dpToPx(latestCalibration.offsetX)
            y = dpToPx(latestCalibration.offsetY)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(serviceLifecycleOwner)
            setViewTreeViewModelStoreOwner(serviceLifecycleOwner)
            setViewTreeSavedStateRegistryOwner(serviceLifecycleOwner)

            // Collapse gracefully when the user taps outside the expanded card.
            setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_OUTSIDE &&
                    latestState is IslandState.Expanded
                ) {
                    IslandStateRepository.collapse()
                }
                false
            }

            setContent {
                val state by IslandStateRepository.state.collectAsStateWithLifecycle()
                val calibration by calibrationStore.settings.collectAsStateWithLifecycle(
                    initialValue = CalibrationSettings.DEFAULT
                )

                DynamicIslandTheme {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        DynamicIslandComposable(
                            state = state,
                            calibration = calibration,
                            onTap = {
                                val current = state
                                if (calibration.pillTapAction == PillTapAction.OPEN_APP && current !is IslandState.Expanded) {
                                    val target = when (current) {
                                        is IslandState.Compact -> current.activity
                                        is IslandState.Split -> current.primary
                                        else -> null
                                    }
                                    if (target != null) {
                                        IslandActionBridge.onOpenSourceApp(this@IslandOverlayService, target)
                                    }
                                } else {
                                    IslandStateRepository.toggleExpand()
                                }
                            },
                            onLongPress = { IslandStateRepository.expand() },
                            onSwipeUp = { IslandStateRepository.collapse() },
                            onSecondaryTap = { IslandStateRepository.promoteSecondary() },
                            onPlayPause = { IslandActionBridge.onPlayPause(it) },
                            onSkipNext = { IslandActionBridge.onSkipNext(it) },
                            onSkipPrev = { IslandActionBridge.onSkipPrev(it) },
                            onAnswerCall = { IslandActionBridge.onAnswerCall(it) },
                            onDeclineCall = { IslandActionBridge.onDeclineCall(it) },
                            onDismiss = { IslandActionBridge.onDismiss(it) },
                            onOpenActivity = { IslandActionBridge.onOpenSourceApp(this@IslandOverlayService, it) },
                            onCopyOtp = { IslandActionBridge.onCopyOtp(this@IslandOverlayService, it) },
                        )
                    }
                }
            }
        }

        runCatching {
            windowManager.addView(composeView, params)
            overlayView = composeView
            layoutParams = params
        }
    }

    private fun detachOverlayView() {
        val view = overlayView ?: return
        runCatching {
            windowManager.removeViewImmediate(view)
        }
        overlayView = null
        layoutParams = null
    }

    /**
     * Dynamically wraps ONLY the pill/bubble bounds in Idle, Compact, and Split states so
     * touches everywhere else on the status bar pass straight through to underlying apps.
     * Shrinking is briefly deferred so the spring collapse never visually clips.
     */
    private fun applyWindowBounds(
        state: IslandState,
        calibration: CalibrationSettings,
        animateShrink: Boolean,
    ) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val (targetW, targetH) = computeTargetWindowSizePx(state, calibration)
        val targetX = dpToPx(calibration.offsetX)
        val targetY = dpToPx(calibration.offsetY)

        val isShrinking = targetW < params.width || targetH < params.height

        shrinkJob?.cancel()

        if (animateShrink && isShrinking) {
            // Update position offsets immediately; tighten bounds after spring settles.
            if (params.x != targetX || params.y != targetY) {
                params.x = targetX
                params.y = targetY
                runCatching { windowManager.updateViewLayout(view, params) }
            }
            shrinkJob = lifecycleScope.launch {
                delay(SHRINK_SETTLE_DELAY_MS)
                val activeView = overlayView ?: return@launch
                val activeParams = layoutParams ?: return@launch
                val (finalW, finalH) = computeTargetWindowSizePx(latestState, latestCalibration)
                activeParams.width = finalW
                activeParams.height = finalH
                activeParams.x = dpToPx(latestCalibration.offsetX)
                activeParams.y = dpToPx(latestCalibration.offsetY)
                runCatching { windowManager.updateViewLayout(activeView, activeParams) }
            }
        } else {
            params.width = targetW
            params.height = targetH
            params.x = targetX
            params.y = targetY
            runCatching { windowManager.updateViewLayout(view, params) }
        }
    }

    private fun computeTargetWindowSizePx(
        state: IslandState,
        calibration: CalibrationSettings,
    ): Pair<Int, Int> {
        val maxScreenW = resources.displayMetrics.widthPixels
        val baseW = calibration.pillWidthDp
        val baseH = calibration.pillHeightDp.coerceAtLeast(36)

        // Small shadow/spring-overshoot cushion keeps borders & shadows unclipped.
        val (widthDp, heightDp) = when (state) {
            is IslandState.Idle -> {
                if (calibration.showIdleCutout) {
                    (baseW + 8) to (calibration.pillHeightDp + 8)
                } else {
                    1 to 1
                }
            }

            is IslandState.Compact -> {
                val pillW = maxOf(baseW + 82, IslandDimensions.CompactDefaultWidth.value.toInt())
                (pillW + 16) to (baseH + 14)
            }

            is IslandState.Split -> {
                val pillW = maxOf(baseW + 48, IslandDimensions.SplitPrimaryWidth.value.toInt())
                val totalW = pillW + IslandDimensions.SplitBubbleGap.value.toInt() + baseH
                (totalW + 18) to (baseH + 14)
            }

            is IslandState.Expanded -> {
                val cardW = calibration.expandedWidthDp.coerceIn(280, 390)
                val cardH = IslandDimensions.expandedHeightFor(state.activity.type, calibration).value.toInt()
                (cardW + 32) to (cardH + 36)
            }
        }

        val widthPx = if (state is IslandState.Idle && !calibration.showIdleCutout) {
            1
        } else {
            dpToPx(widthDp).coerceAtMost(maxScreenW)
        }
        val heightPx = if (state is IslandState.Idle && !calibration.showIdleCutout) {
            1
        } else {
            dpToPx(heightDp)
        }
        return widthPx to heightPx
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).roundToInt()

    companion object {
        private const val CHANNEL_ID = "island_overlay_channel"
        private const val NOTIFICATION_ID = 4201
        private const val SHRINK_SETTLE_DELAY_MS = 420L

        const val ACTION_START = "com.islandos.app.action.START_OVERLAY"
        const val ACTION_STOP = "com.islandos.app.action.STOP_OVERLAY"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, IslandOverlayService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, IslandOverlayService::class.java))
        }
    }
}
