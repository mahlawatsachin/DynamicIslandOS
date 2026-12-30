package com.islandos.app.service

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.islandos.app.data.CalibrationStore
import com.islandos.app.data.IslandStateRepository
import com.islandos.app.model.ActivityType
import com.islandos.app.model.IslandActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.min

/**
 * Listens to active system media sessions and high-signal notifications (calls, OTP codes,
 * turn-by-turn navigation, timers, deliveries/downloads, recordings, alerts) and feeds them
 * into [IslandStateRepository].
 */
class IslandNotificationListener : NotificationListenerService(),
    IslandActionBridge.MediaControlDelegate {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeMediaController: MediaController? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isPositionTickerRunning = false
    private var listenerScope: CoroutineScope? = null

    @Volatile
    private var otpEnabled: Boolean = true

    @Volatile
    private var navigationEnabled: Boolean = true

    @Volatile
    private var notifAutoDismissMs: Long = 6_000L

    @Volatile
    private var autoExpandNotifications: Boolean = false

    private val componentName by lazy {
        ComponentName(this, IslandNotificationListener::class.java)
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindBestMediaController(controllers)
    }

    private val mediaCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushCurrentMediaActivity()
            updatePositionTicker(state)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushCurrentMediaActivity()
        }

        override fun onSessionDestroyed() {
            clearMediaController()
            refreshActiveMediaSessions()
        }
    }

    private val positionTicker = object : Runnable {
        override fun run() {
            val controller = activeMediaController
            val playback = controller?.playbackState
            if (playback?.state == PlaybackState.STATE_PLAYING) {
                pushCurrentMediaActivity()
                mainHandler.postDelayed(this, 1_000L)
            } else {
                isPositionTickerRunning = false
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        IslandActionBridge.registerMediaDelegate(this)

        listenerScope?.cancel()
        listenerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scope ->
            scope.launch {
                CalibrationStore(applicationContext).settings.collect { settings ->
                    otpEnabled = settings.eventOtp
                    navigationEnabled = settings.eventNavigation
                    notifAutoDismissMs = settings.notificationAutoDismissSeconds.coerceIn(3, 15) * 1_000L
                    autoExpandNotifications = settings.autoExpandNotifications
                    if (!settings.eventOtp) {
                        IslandStateRepository.removeByType(ActivityType.OTP)
                    }
                    if (!settings.eventNavigation) {
                        IslandStateRepository.removeByType(ActivityType.NAVIGATION)
                    }
                }
            }
        }

        mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        try {
            mediaSessionManager?.addOnActiveSessionsChangedListener(sessionsListener, componentName)
            refreshActiveMediaSessions()
        } catch (_: SecurityException) {
            // Permission may have been revoked asynchronously.
        }

        // Hydrate currently active ongoing notifications (calls, timers, deliveries).
        runCatching {
            activeNotifications?.forEach { processNotification(it) }
        }
    }

    override fun onListenerDisconnected() {
        _isConnected.value = false
        IslandActionBridge.registerMediaDelegate(null)
        listenerScope?.cancel()
        listenerScope = null
        mainHandler.removeCallbacks(positionTicker)
        isPositionTickerRunning = false
        clearMediaController()
        runCatching {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        }
        mediaSessionManager = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        processNotification(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        IslandStateRepository.removeByNotificationKey(sbn.key)
        IslandActionBridge.clearActivityIntents("notif:${sbn.key}")
    }

    // --- IslandActionBridge.MediaControlDelegate ---

    override fun playPause() {
        val controller = activeMediaController ?: return
        val state = controller.playbackState?.state
        if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }

    override fun skipNext() {
        activeMediaController?.transportControls?.skipToNext()
    }

    override fun skipPrev() {
        activeMediaController?.transportControls?.skipToPrevious()
    }

    // --- Media Session Handling ---

    private fun refreshActiveMediaSessions() {
        val manager = mediaSessionManager ?: return
        try {
            val controllers = manager.getActiveSessions(componentName)
            bindBestMediaController(controllers)
        } catch (_: SecurityException) {
            clearMediaController()
        }
    }

    private fun bindBestMediaController(controllers: List<MediaController>?) {
        if (controllers.isNullOrEmpty()) {
            clearMediaController()
            return
        }

        val best = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_BUFFERING
        } ?: controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PAUSED &&
                it.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) != null
        } ?: controllers.firstOrNull()

        if (best == null) {
            clearMediaController()
            return
        }

        if (activeMediaController?.sessionToken == best.sessionToken) {
            pushCurrentMediaActivity()
            return
        }

        runCatching { activeMediaController?.unregisterCallback(mediaCallback) }
        activeMediaController = best
        best.registerCallback(mediaCallback, mainHandler)
        pushCurrentMediaActivity()
        updatePositionTicker(best.playbackState)
    }

    private fun clearMediaController() {
        val previousPackage = activeMediaController?.packageName
        runCatching { activeMediaController?.unregisterCallback(mediaCallback) }
        activeMediaController = null
        mainHandler.removeCallbacks(positionTicker)
        isPositionTickerRunning = false
        if (previousPackage != null) {
            IslandStateRepository.removeActivity("media:$previousPackage")
        }
    }

    private fun updatePositionTicker(state: PlaybackState?) {
        if (state?.state == PlaybackState.STATE_PLAYING) {
            if (!isPositionTickerRunning) {
                isPositionTickerRunning = true
                mainHandler.postDelayed(positionTicker, 1_000L)
            }
        } else {
            mainHandler.removeCallbacks(positionTicker)
            isPositionTickerRunning = false
        }
    }

    private fun pushCurrentMediaActivity() {
        val controller = activeMediaController ?: return
        val pkg = controller.packageName
        if (pkg == packageName) return

        val playback = controller.playbackState
        val stateCode = playback?.state ?: PlaybackState.STATE_NONE
        if (stateCode == PlaybackState.STATE_STOPPED || stateCode == PlaybackState.STATE_NONE) {
            IslandStateRepository.removeActivity("media:$pkg")
            return
        }

        val metadata = controller.metadata ?: return
        val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: return

        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?.takeIf { it.isNotBlank() }
            ?: ""

        val durationMs = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
        val rawPosition = playback?.position?.coerceAtLeast(0L) ?: 0L
        val elapsedSinceUpdate = if (stateCode == PlaybackState.STATE_PLAYING && playback != null) {
            (android.os.SystemClock.elapsedRealtime() - playback.lastPositionUpdateTime)
                .coerceAtLeast(0L)
        } else {
            0L
        }
        val currentPos = if (durationMs > 0L) {
            (rawPosition + elapsedSinceUpdate).coerceIn(0L, durationMs)
        } else {
            rawPosition
        }
        val progress = if (durationMs > 0L) currentPos.toFloat() / durationMs.toFloat() else null

        val rawArt = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val scaledArt = rawArt?.let { scaleBitmapDown(it, maxDimension = 192) }

        val isPlaying = stateCode == PlaybackState.STATE_PLAYING ||
            stateCode == PlaybackState.STATE_BUFFERING

        val activityId = "media:$pkg"
        IslandActionBridge.registerContentIntent(activityId, controller.sessionActivity)

        IslandStateRepository.pushActivity(
            IslandActivity(
                id = activityId,
                type = ActivityType.MEDIA,
                title = title,
                subtitle = artist,
                progress = progress,
                isPlaying = isPlaying,
                packageName = pkg,
                durationMs = durationMs,
                positionMs = currentPos,
                artwork = scaledArt,
            )
        )
    }

    // --- Notification Parsing ---

    private fun processNotification(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        // Ignore our own notifications and group summary shells.
        if (pkg == packageName) return
        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        // Media notifications are handled cleanly via MediaSessionManager above.
        if (notification.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return

        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val categorySafe = notification.category
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val isNav = navigationEnabled && isNavigationNotification(pkg, title, text, subText, bigText, categorySafe)

        val isCall = categorySafe == Notification.CATEGORY_CALL || isCallStyle(notification)
        val hasChronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        val isCountDown = extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)
        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progressValue = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val isIndeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val isOngoing = sbn.isOngoing

        val rankingPriority = notification.priority

        // Filter low-priority / background noise so the island remains high-signal.
        val isHighSignalSpecial = isCall || isNav || hasChronometer || (progressMax > 0 && !isIndeterminate)
        if (!isHighSignalSpecial && rankingPriority <= Notification.PRIORITY_LOW) {
            return
        }

        val activityId = "notif:${sbn.key}"
        IslandActionBridge.registerContentIntent(activityId, notification.contentIntent)

        when {
            isCall -> {
                val (answerIntent, declineIntent) = extractCallActions(notification)
                IslandActionBridge.registerCallIntents(activityId, answerIntent, declineIntent)
                val incoming = answerIntent != null || notification.fullScreenIntent != null
                IslandStateRepository.pushActivity(
                    IslandActivity(
                        id = activityId,
                        type = ActivityType.CALL,
                        title = title.ifBlank { "Call" },
                        subtitle = text.ifBlank { if (incoming) "Incoming call" else "Ongoing call" },
                        isIncomingCall = incoming,
                        packageName = pkg,
                        startedAtMs = notification.`when`.takeIf { it > 0L }
                            ?: System.currentTimeMillis(),
                        notificationKey = sbn.key,
                    ),
                    autoExpand = incoming,
                )
            }

            isNav -> {
                val parsed = parseNavigation(title, text, subText, bigText)
                IslandStateRepository.pushActivity(
                    IslandActivity(
                        id = activityId,
                        type = ActivityType.NAVIGATION,
                        title = parsed.instruction,
                        subtitle = parsed.streetOrDetail,
                        statusTag = parsed.maneuverTag,
                        navDistance = parsed.shortDistance,
                        navEta = parsed.etaSummary,
                        packageName = pkg,
                        notificationKey = sbn.key,
                    )
                )
            }

            isRecordingNotification(pkg, title, text, isOngoing) -> {
                IslandStateRepository.pushActivity(
                    IslandActivity(
                        id = activityId,
                        type = ActivityType.RECORDING,
                        title = title.ifBlank { "Recording" },
                        subtitle = text,
                        packageName = pkg,
                        startedAtMs = notification.`when`.takeIf { it > 0L }
                            ?: System.currentTimeMillis(),
                        notificationKey = sbn.key,
                    )
                )
            }

            hasChronometer && (isOngoing || categorySafe == Notification.CATEGORY_ALARM || isTimerText(title, text)) -> {
                val whenTime = notification.`when`.takeIf { it > 0L } ?: System.currentTimeMillis()
                IslandStateRepository.pushActivity(
                    IslandActivity(
                        id = activityId,
                        type = ActivityType.TIMER,
                        title = title.ifBlank { "Timer" },
                        subtitle = text,
                        chronometerEndTime = whenTime,
                        isCountDown = isCountDown || whenTime > System.currentTimeMillis(),
                        startedAtMs = sbn.postTime,
                        packageName = pkg,
                        notificationKey = sbn.key,
                    )
                )
            }

            progressMax > 0 && !isIndeterminate -> {
                val ratio = (progressValue.toFloat() / progressMax.toFloat()).coerceIn(0f, 1f)
                val isDelivery = isDeliveryNotification(pkg, title, text)
                val isDownload = isDownloadNotification(pkg, title, text)
                IslandStateRepository.pushActivity(
                    IslandActivity(
                        id = activityId,
                        type = if (isDelivery || isDownload) ActivityType.DELIVERY else ActivityType.ALERT,
                        title = title.ifBlank {
                            when {
                                isDownload -> "Downloading"
                                isDelivery -> "Delivery"
                                else -> "Progress"
                            }
                        },
                        subtitle = text.ifBlank { "${(ratio * 100).toInt()}%" },
                        progress = ratio,
                        packageName = pkg,
                        notificationKey = sbn.key,
                    )
                )
            }

            isDeliveryNotification(pkg, title, text) && isOngoing -> {
                IslandStateRepository.pushActivity(
                    IslandActivity(
                        id = activityId,
                        type = ActivityType.DELIVERY,
                        title = title,
                        subtitle = text,
                        progress = 0.6f,
                        packageName = pkg,
                        notificationKey = sbn.key,
                    )
                )
            }

            otpEnabled && !isOngoing && extractOtpCode(title, text) != null -> {
                val code = extractOtpCode(title, text)!!
                IslandStateRepository.pushActivity(
                    IslandActivity(
                        id = activityId,
                        type = ActivityType.OTP,
                        title = code,
                        subtitle = title.ifBlank { "Verification code" },
                        otpCode = code,
                        packageName = pkg,
                        notificationKey = sbn.key,
                        autoDismissMs = 20_000L,
                    ),
                    autoExpand = true,
                )
            }

            !isOngoing && (
                categorySafe == Notification.CATEGORY_MESSAGE ||
                    (rankingPriority >= Notification.PRIORITY_HIGH &&
                        (categorySafe == Notification.CATEGORY_ALARM ||
                            categorySafe == Notification.CATEGORY_EVENT ||
                            categorySafe == Notification.CATEGORY_ERROR))
                ) -> {
                IslandStateRepository.pushActivity(
                    IslandActivity(
                        id = activityId,
                        type = ActivityType.ALERT,
                        title = title,
                        subtitle = text,
                        packageName = pkg,
                        notificationKey = sbn.key,
                        autoDismissMs = notifAutoDismissMs,
                    ),
                    autoExpand = autoExpandNotifications,
                )
            }
        }
    }

    private fun isCallStyle(notification: Notification): Boolean {
        val template = notification.extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        return template.contains("CallStyle", ignoreCase = true)
    }

    private fun extractCallActions(notification: Notification): Pair<PendingIntent?, PendingIntent?> {
        var answer: PendingIntent? = null
        var decline: PendingIntent? = null
        val actions = notification.actions ?: return null to null

        for (action in actions) {
            val label = action.title?.toString()?.lowercase().orEmpty()
            when {
                answer == null && (label.contains("answer") || label.contains("accept") || label.contains("pick up")) -> {
                    answer = action.actionIntent
                }

                decline == null && (label.contains("decline") || label.contains("reject") || label.contains("hang up") || label.contains("end")) -> {
                    decline = action.actionIntent
                }
            }
        }
        return answer to decline
    }

    private fun extractOtpCode(title: String, text: String): String? {
        val combined = "$title $text"
        val lower = combined.lowercase()
        val hasOtpKeyword = OTP_KEYWORDS.any { lower.contains(it) }
        if (!hasOtpKeyword) return null
        return OTP_CODE_REGEX.find(combined)?.value
    }

    private fun isRecordingNotification(
        pkg: String,
        title: String,
        text: String,
        isOngoing: Boolean,
    ): Boolean {
        if (!isOngoing) return false
        val combined = "$pkg $title $text".lowercase()
        return combined.contains("recording") ||
            combined.contains("screen record") ||
            combined.contains("voice recorder")
    }

    private fun isTimerText(title: String, text: String): Boolean {
        val combined = "$title $text".lowercase()
        return combined.contains("timer") ||
            combined.contains("countdown") ||
            combined.contains("stopwatch")
    }

    private fun isDownloadNotification(pkg: String, title: String, text: String): Boolean {
        val combined = "$pkg $title $text".lowercase()
        return combined.contains("download") ||
            combined.contains("uploading") ||
            combined.contains("quick share") ||
            combined.contains("nearby share") ||
            pkg.contains("providers.downloads")
    }

    private data class ParsedNavigation(
        val instruction: String,
        val streetOrDetail: String,
        val maneuverTag: String,
        val shortDistance: String?,
        val etaSummary: String?,
    )

    private fun isNavigationNotification(
        pkg: String,
        title: String,
        text: String,
        subText: String,
        bigText: String,
        category: String?,
    ): Boolean {
        val pkgLower = pkg.lowercase()
        val combined = "$title $text $subText $bigText".lowercase()
        val isNavPkg = pkgLower.contains("apps.maps") ||
            pkgLower.contains("waze") ||
            pkgLower.contains("mappls") ||
            pkgLower.contains("mapmyindia") ||
            pkgLower.contains("here.app.maps") ||
            pkgLower.contains("sygic") ||
            pkgLower.contains("osmand")
        val isNavCategory = category == Notification.CATEGORY_NAVIGATION
        val hasTurnHint = combined.contains("turn left") ||
            combined.contains("turn right") ||
            combined.contains("u-turn") ||
            combined.contains("roundabout") ||
            combined.contains("head north") ||
            combined.contains("head south") ||
            combined.contains("head east") ||
            combined.contains("head west") ||
            combined.contains("keep left") ||
            combined.contains("keep right") ||
            combined.contains("merge onto") ||
            combined.contains("exit ") ||
            combined.contains("continue onto") ||
            combined.contains("your destination")
        return isNavCategory || (isNavPkg && (hasTurnHint || combined.contains("min") || combined.contains("km")))
    }

    private fun parseNavigation(
        title: String,
        text: String,
        subText: String,
        bigText: String,
    ): ParsedNavigation {
        val combined = listOf(title, text, subText, bigText).filter { it.isNotBlank() }.joinToString(" · ")
        val lower = combined.lowercase()

        val maneuverTag = when {
            lower.contains("u-turn") || lower.contains("u turn") -> "uturn"
            lower.contains("roundabout") || lower.contains("traffic circle") -> "roundabout"
            lower.contains("arrive") || lower.contains("destination") -> "arrive"
            lower.contains("slight left") || lower.contains("keep left") -> "slight_left"
            lower.contains("slight right") || lower.contains("keep right") -> "slight_right"
            lower.contains("turn left") || lower.contains("left onto") -> "turn_left"
            lower.contains("turn right") || lower.contains("right onto") -> "turn_right"
            lower.contains("merge") -> "merge"
            lower.contains("exit") -> "exit"
            else -> "straight"
        }

        val distanceMatch = NAV_DISTANCE_REGEX.find(combined)?.value?.trim()
        val etaMatch = NAV_ETA_REGEX.find(combined)?.value?.trim()

        val instruction = title.ifBlank { text.ifBlank { "Navigating" } }
        val detail = when {
            text.isNotBlank() && text != instruction -> text
            bigText.isNotBlank() && bigText != instruction -> bigText
            subText.isNotBlank() -> subText
            else -> etaMatch ?: "Live directions"
        }
        val etaSummary = when {
            subText.isNotBlank() && (subText.contains("min", ignoreCase = true) || subText.contains("km", ignoreCase = true)) -> subText
            etaMatch != null && distanceMatch != null -> "$etaMatch · $distanceMatch"
            etaMatch != null -> etaMatch
            else -> distanceMatch
        }

        return ParsedNavigation(
            instruction = instruction,
            streetOrDetail = detail,
            maneuverTag = maneuverTag,
            shortDistance = distanceMatch ?: etaMatch,
            etaSummary = etaSummary,
        )
    }

    private fun isDeliveryNotification(pkg: String, title: String, text: String): Boolean {
        val combined = "$pkg $title $text".lowercase()
        return combined.contains("delivery") ||
            combined.contains("arriving") ||
            combined.contains("driver") ||
            combined.contains("swiggy") ||
            combined.contains("zomato") ||
            combined.contains("uber") ||
            combined.contains("ola") ||
            combined.contains("rapido") ||
            combined.contains("blinkit") ||
            combined.contains("zepto") ||
            combined.contains("doordash") ||
            combined.contains("amazon")
    }

    private fun scaleBitmapDown(source: Bitmap, maxDimension: Int): Bitmap {
        val largest = maxOf(source.width, source.height)
        if (largest <= maxDimension) return source
        val scale = min(1f, maxDimension.toFloat() / largest.toFloat())
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    companion object {
        private val OTP_KEYWORDS = listOf(
            "otp",
            "verification code",
            "verify code",
            "security code",
            "one-time",
            "one time password",
            "passcode",
            "login code",
            "auth code",
            "2fa",
            "pin is",
        )
        private val OTP_CODE_REGEX = Regex("\\b\\d{4,8}\\b")
        private val NAV_DISTANCE_REGEX = Regex("\\b\\d+(?:\\.\\d+)?\\s?(?:m|km|mi|ft)\\b", RegexOption.IGNORE_CASE)
        private val NAV_ETA_REGEX = Regex("\\b\\d+\\s?(?:hr|h)?\\s?\\d*\\s?min\\b", RegexOption.IGNORE_CASE)

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun requestRebind(context: Context) {
            runCatching {
                NotificationListenerService.requestRebind(
                    ComponentName(context, IslandNotificationListener::class.java)
                )
            }
        }
    }
}
