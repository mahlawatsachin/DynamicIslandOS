package com.islandos.app.service

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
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
import com.islandos.app.extras.DetachableFloatingChipView
import com.islandos.app.extras.EdgeLightingGlow
import com.islandos.app.extras.MicroTelemetryChip
import com.islandos.app.extras.TelemetryMonitor
import com.islandos.app.extras.TopEdgeProgressBar
import com.islandos.app.intelligence.ContextMonitor
import com.islandos.app.intelligence.FilterManager
import com.islandos.app.model.ActivityType
import com.islandos.app.model.CalibrationSettings
import com.islandos.app.model.IslandActivity
import com.islandos.app.model.IslandState
import com.islandos.app.model.PillTapAction
import com.islandos.app.ui.MainActivity
import com.islandos.app.ui.components.DynamicIslandComposable
import com.islandos.app.ui.components.IslandDimensions
import com.islandos.app.ui.effects.rememberAutoDimFactor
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
 * Core system-wide overlay engine hosting:
 * 1. Dynamic Island pill (`ComposeView` with dynamic touch-through bounds)
 * 2. Out-of-Notch top edge progress bar, edge lighting glow & micro-telemetry chip (non-touchable)
 * 3. Detachable draggable mini floating chip window
 *
 * Hardened for Android 14–16 / Vivo OriginOS 6 with landscape auto-hide.
 */
class IslandOverlayService : LifecycleService() {

    private lateinit var windowManager: WindowManager
    private lateinit var calibrationStore: CalibrationStore
    private lateinit var serviceLifecycleOwner: ServiceLifecycleOwner
    private lateinit var systemEventMonitor: SystemEventMonitor
    private lateinit var telemetryMonitor: TelemetryMonitor
    private var keyguardManager: KeyguardManager? = null
    private var powerManager: PowerManager? = null

    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var edgeOverlayView: ComposeView? = null
    private var floatingChipView: ComposeView? = null
    private var floatingChipParams: WindowManager.LayoutParams? = null

    private var latestCalibration: CalibrationSettings = CalibrationSettings.DEFAULT
    private var latestState: IslandState = IslandState.Idle
    private var isLandscape = false
    private var isCameraActive = false
    private var isLockscreen = false
    private var isAodOrScreenOff = false
    private var screenReceiverRegistered = false
    private var shrinkJob: Job? = null

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshScreenFlags()
            updateAutoHideVisibility()
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        calibrationStore = CalibrationStore(applicationContext)
        systemEventMonitor = SystemEventMonitor(applicationContext)
        telemetryMonitor = TelemetryMonitor(applicationContext)
        serviceLifecycleOwner = ServiceLifecycleOwner()
        serviceLifecycleOwner.onCreate()

        isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        refreshScreenFlags()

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
        attachEdgeOverlayView()
        serviceLifecycleOwner.onStart()
        systemEventMonitor.start(latestCalibration)
        telemetryMonitor.start(latestCalibration)
        registerScreenReceiver()
        _isRunning.value = true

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
                IslandStateRepository.setCommuteLockEnabled(calibration.commuteLockEnabled)
                IslandStateRepository.setPinnedPriorityPackages(calibration.pinnedPriorityPackages)
                systemEventMonitor.updateSettings(calibration)
                telemetryMonitor.updateSettings(calibration)
                updateAutoHideVisibility()
                applyWindowBounds(state = state, calibration = calibration, animateShrink = stateChanged)
            }
        }

        lifecycleScope.launch {
            IslandStateRepository.telemetry.collect { snapshot ->
                if (snapshot.isCameraActive != isCameraActive) {
                    isCameraActive = snapshot.isCameraActive
                    updateAutoHideVisibility()
                }
            }
        }

        lifecycleScope.launch {
            IslandStateRepository.detachedChip.collect { chip ->
                if (chip != null && latestCalibration.detachableChipEnabled) {
                    showOrUpdateFloatingChip()
                } else {
                    removeFloatingChip()
                }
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
        isLandscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        updateAutoHideVisibility()
        applyWindowBounds(
            state = latestState,
            calibration = latestCalibration,
            animateShrink = false,
        )
    }

    override fun onDestroy() {
        shrinkJob?.cancel()
        if (screenReceiverRegistered) {
            runCatching { unregisterReceiver(screenStateReceiver) }
            screenReceiverRegistered = false
        }
        if (::systemEventMonitor.isInitialized) systemEventMonitor.stop()
        if (::telemetryMonitor.isInitialized) telemetryMonitor.stop()
        removeFloatingChip()
        detachEdgeOverlayView()
        detachOverlayView()
        serviceLifecycleOwner.onStop()
        serviceLifecycleOwner.onDestroy()
        _isRunning.value = false
        super.onDestroy()
    }

    private fun registerScreenReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            ContextCompat.registerReceiver(this, screenStateReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            screenReceiverRegistered = true
        }
    }

    private fun refreshScreenFlags() {
        isLockscreen = runCatching { keyguardManager?.isKeyguardLocked == true }.getOrDefault(false)
        isAodOrScreenOff = runCatching { powerManager?.isInteractive == false }.getOrDefault(false)
    }

    private fun updateAutoHideVisibility() {
        val autoHide = FilterManager.shouldAutoHide(
            isLandscape = isLandscape,
            isCameraActive = isCameraActive,
            isLockscreen = isLockscreen,
            isAodOrScreenOff = isAodOrScreenOff,
            settings = latestCalibration,
        )
        val allowExpandedOverride = isLandscape && !isCameraActive && !isLockscreen && !isAodOrScreenOff &&
            latestState is IslandState.Expanded
        val hideOverlay = autoHide && !allowExpandedOverride
        val overlayVisibility = if (hideOverlay) View.GONE else View.VISIBLE
        overlayView?.visibility = overlayVisibility
        edgeOverlayView?.visibility = if (autoHide) View.GONE else View.VISIBLE
        floatingChipView?.visibility = overlayVisibility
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
            applyCutoutMode(this)
        }

        val composeView = ComposeView(this).apply {
            attachLifecycleOwners(this)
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
                val ripple by IslandStateRepository.rippleTrigger.collectAsStateWithLifecycle()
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
                            rippleTrigger = ripple,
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
                            onSeekMedia = { act, pos -> IslandActionBridge.onSeekMedia(act, pos) },
                            onOpenAudioOutput = { IslandActionBridge.onOpenAudioOutputSwitcher(this@IslandOverlayService) },
                            onAnswerCall = { IslandActionBridge.onAnswerCall(it) },
                            onDeclineCall = { IslandActionBridge.onDeclineCall(it) },
                            onDismiss = { IslandActionBridge.onDismiss(it) },
                            onOpenActivity = { IslandActionBridge.onOpenSourceApp(this@IslandOverlayService, it) },
                            onCopyOtp = { IslandActionBridge.onCopyOtp(this@IslandOverlayService, it) },
                            onQuickReply = { act, text -> IslandActionBridge.onQuickReply(this@IslandOverlayService, act, text) },
                            onMutePackage1h = { IslandActionBridge.onMutePackage1h(this@IslandOverlayService, it) },
                            onSaveToMindSpace = { IslandActionBridge.onSaveToMindSpace(this@IslandOverlayService, it, calibration.mindSpaceDefaultFolder) },
                            onOpenUrl = { IslandActionBridge.onOpenUrl(this@IslandOverlayService, it) },
                            onShareText = { IslandActionBridge.onShareText(this@IslandOverlayService, it) },
                            onCopyText = { text, label -> IslandActionBridge.onCopyClipboard(this@IslandOverlayService, text, label) },
                            onCopyTracking = { IslandActionBridge.onCopyTracking(this@IslandOverlayService, it) },
                            onDetachActivity = { IslandStateRepository.detachActivity(it) },
                            onSwipeHorizontal = { forward ->
                                val active = when (state) {
                                    is IslandState.Compact -> (state as IslandState.Compact).activity
                                    is IslandState.Split -> (state as IslandState.Split).primary
                                    is IslandState.Expanded -> (state as IslandState.Expanded).activity
                                    IslandState.Idle -> null
                                }
                                if (active?.type == ActivityType.MEDIA) {
                                    if (forward) IslandActionBridge.onSkipNext(active) else IslandActionBridge.onSkipPrev(active)
                                } else {
                                    IslandStateRepository.cycleActivity(forward)
                                }
                            },
                            onIdleSingleTap = {
                                IslandActionBridge.onExecuteIdleShortcut(
                                    this@IslandOverlayService,
                                    calibration.idleSingleTap,
                                    calibration.mindSpaceDefaultFolder,
                                )
                            },
                            onIdleDoubleTap = {
                                IslandActionBridge.onExecuteIdleShortcut(
                                    this@IslandOverlayService,
                                    calibration.idleDoubleTap,
                                    calibration.mindSpaceDefaultFolder,
                                )
                            },
                            onIdleLongPress = {
                                IslandActionBridge.onExecuteIdleShortcut(
                                    this@IslandOverlayService,
                                    calibration.idleLongPress,
                                    calibration.mindSpaceDefaultFolder,
                                )
                            },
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

    private fun attachEdgeOverlayView() {
        if (edgeOverlayView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            dpToPx(28),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            applyCutoutMode(this)
        }

        val view = ComposeView(this).apply {
            attachLifecycleOwners(this)
            setContent {
                val state by IslandStateRepository.state.collectAsStateWithLifecycle()
                val telemetry by IslandStateRepository.telemetry.collectAsStateWithLifecycle()
                val calibration by calibrationStore.settings.collectAsStateWithLifecycle(
                    initialValue = CalibrationSettings.DEFAULT
                )
                val dimFactor by rememberAutoDimFactor(
                    enabled = calibration.autoDimEnabled,
                    sleepActive = ContextMonitor.isNightWindowActive(calibration),
                )

                DynamicIslandTheme {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TopEdgeProgressBar(state = state, enabled = calibration.edgeProgressBarEnabled)
                        EdgeLightingGlow(state = state, enabled = calibration.edgeLightingEnabled, dimFactor = dimFactor)
                        Box(modifier = Modifier.fillMaxWidth().padding(top = 2.dp, end = 10.dp)) {
                            MicroTelemetryChip(
                                telemetry = telemetry,
                                enabled = calibration.statusMicroTelemetryEnabled,
                                modifier = Modifier.align(Alignment.TopEnd),
                            )
                        }
                    }
                }
            }
        }

        runCatching {
            windowManager.addView(view, params)
            edgeOverlayView = view
        }
    }

    private fun showOrUpdateFloatingChip() {
        if (floatingChipView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dpToPx(24)
            y = dpToPx(140)
        }

        val view = ComposeView(this).apply {
            attachLifecycleOwners(this)
            setContent {
                val chip by IslandStateRepository.detachedChip.collectAsStateWithLifecycle()
                val active: IslandActivity = chip ?: return@setContent
                DynamicIslandTheme {
                    DetachableFloatingChipView(
                        activity = active,
                        onTap = { IslandStateRepository.reattachDetachedChip() },
                        onClose = { IslandStateRepository.clearDetachedChip() },
                        onDrag = { dx, dy ->
                            val lp = floatingChipParams ?: return@DetachableFloatingChipView
                            lp.x = (lp.x + dx.roundToInt()).coerceAtLeast(0)
                            lp.y = (lp.y + dy.roundToInt()).coerceAtLeast(0)
                            runCatching { windowManager.updateViewLayout(this@apply, lp) }
                        },
                    )
                }
            }
        }

        runCatching {
            windowManager.addView(view, params)
            floatingChipView = view
            floatingChipParams = params
        }
    }

    private fun removeFloatingChip() {
        val view = floatingChipView ?: return
        runCatching { windowManager.removeViewImmediate(view) }
        floatingChipView = null
        floatingChipParams = null
    }

    private fun detachEdgeOverlayView() {
        val view = edgeOverlayView ?: return
        runCatching { windowManager.removeViewImmediate(view) }
        edgeOverlayView = null
    }

    private fun detachOverlayView() {
        val view = overlayView ?: return
        runCatching { windowManager.removeViewImmediate(view) }
        overlayView = null
        layoutParams = null
    }

    private fun attachLifecycleOwners(view: ComposeView) {
        view.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        view.setViewTreeLifecycleOwner(serviceLifecycleOwner)
        view.setViewTreeViewModelStoreOwner(serviceLifecycleOwner)
        view.setViewTreeSavedStateRegistryOwner(serviceLifecycleOwner)
    }

    private fun applyCutoutMode(params: WindowManager.LayoutParams) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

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

        val (widthDp, heightDp) = when (state) {
            is IslandState.Idle -> {
                if (calibration.showIdleCutout) (baseW + 8) to (calibration.pillHeightDp + 8) else 1 to 1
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

        val widthPx = if (state is IslandState.Idle && !calibration.showIdleCutout) 1 else dpToPx(widthDp).coerceAtMost(maxScreenW)
        val heightPx = if (state is IslandState.Idle && !calibration.showIdleCutout) 1 else dpToPx(heightDp)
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
