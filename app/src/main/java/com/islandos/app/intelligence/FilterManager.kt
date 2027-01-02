package com.islandos.app.intelligence

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.islandos.app.data.IslandStateRepository
import com.islandos.app.model.CalibrationSettings
import com.islandos.app.model.FilterMode
import com.islandos.app.model.SmartCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

/**
 * Metadata + cached launcher icon for an installed user app shown in the Filters & Rules screen.
 */
data class ManagedAppInfo(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap? = null,
    val isSystemApp: Boolean = false,
)

/**
 * Central granular filter engine for DynamicIslandOS:
 * - Async, cached installed-app loader with downscaled icons (`Dispatchers.IO`)
 * - Cached & pre-compiled custom Block / Always-Allow keyword matchers
 * - Per-app Blacklist / Whitelist / Mute 1h evaluation
 * - Smart Category toggle checks
 * - Minute-precision Quiet / DND schedule evaluation
 * - Auto-hide rule checks (Landscape/Games, Camera App, Lockscreen, AOD)
 */
object FilterManager {

    private const val APP_ICON_PX = 88

    @Volatile
    private var cachedApps: List<ManagedAppInfo> = emptyList()
    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()

    @Volatile
    private var lastBlockedSource: Set<String> = emptySet()

    @Volatile
    private var cachedBlockedRegex: Regex? = null

    @Volatile
    private var lastAllowedSource: Set<String> = emptySet()

    @Volatile
    private var cachedAllowedRegex: Regex? = null

    private val keywordLock = Any()

    /**
     * Loads installed launchable apps asynchronously on [Dispatchers.IO], caching labels and
     * compact [ImageBitmap] icons so reopening the Filters & Rules screen is instantaneous.
     */
    suspend fun loadInstalledApps(
        context: Context,
        forceRefresh: Boolean = false,
    ): List<ManagedAppInfo> {
        if (!forceRefresh && cachedApps.isNotEmpty()) return cachedApps
        return withContext(Dispatchers.IO) {
            val loaded = runCatching {
                val pm = context.packageManager
                val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
                    .mapNotNull { info ->
                        val activityInfo = info.activityInfo ?: return@mapNotNull null
                        val pkg = activityInfo.packageName ?: return@mapNotNull null
                        if (pkg == context.packageName) return@mapNotNull null
                        val appInfo = activityInfo.applicationInfo
                        val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                            (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                        val label = info.loadLabel(pm)?.toString()
                            ?.takeIf { it.isNotBlank() }
                            ?: pkg
                        val iconBitmap = iconCache[pkg] ?: runCatching {
                            drawableToImageBitmap(info.loadIcon(pm), APP_ICON_PX)
                        }.getOrNull()?.also { bmp ->
                            iconCache[pkg] = bmp
                        }
                        ManagedAppInfo(
                            packageName = pkg,
                            label = label,
                            icon = iconBitmap,
                            isSystemApp = isSys,
                        )
                    }
                    .distinctBy { it.packageName }
                    .sortedWith(compareBy<ManagedAppInfo> { it.isSystemApp }.thenBy { it.label.lowercase() })
            }.getOrDefault(emptyList())
            if (loaded.isNotEmpty()) {
                cachedApps = loaded
            }
            loaded
        }
    }

    /**
     * Returns whether notifications from [packageName] are allowed under the active
     * Blacklist/Whitelist mode and temporary 1h mute table.
     */
    fun isPackageAllowed(packageName: String, settings: CalibrationSettings): Boolean {
        if (IslandStateRepository.isPackageMuted(packageName)) return false
        return when (settings.appFilterMode) {
            FilterMode.OFF -> true
            FilterMode.WHITELIST -> settings.filteredPackages.contains(packageName)
            FilterMode.BLACKLIST -> !settings.filteredPackages.contains(packageName)
        }
    }

    /**
     * Returns `true` if the user explicitly blocked or filtered out [packageName].
     * Used by the Per-App Manager quick tabs (`Allowed`, `Blocked`, `Muted`).
     */
    fun isPackageBlockedByRule(packageName: String, settings: CalibrationSettings): Boolean =
        when (settings.appFilterMode) {
            FilterMode.OFF -> false
            FilterMode.BLACKLIST -> settings.filteredPackages.contains(packageName)
            FilterMode.WHITELIST -> !settings.filteredPackages.contains(packageName)
        }

    /**
     * Checks cached custom Always-Allow keywords against [text].
     */
    fun matchesAllowedKeyword(text: String, settings: CalibrationSettings): Boolean {
        val regex = allowedKeywordRegex(settings.allowedKeywords) ?: return false
        return regex.containsMatchIn(text)
    }

    /**
     * Checks cached custom Block keywords against [text].
     */
    fun matchesBlockedKeyword(text: String, settings: CalibrationSettings): Boolean {
        val regex = blockedKeywordRegex(settings.blockedKeywords) ?: return false
        return regex.containsMatchIn(text)
    }

    /**
     * Returns `true` if the given [SmartCategory] toggle is enabled in [settings].
     */
    fun isCategoryEnabled(category: SmartCategory, settings: CalibrationSettings): Boolean =
        when (category) {
            SmartCategory.CALLS -> settings.categoryCalls
            SmartCategory.MEDIA -> settings.categoryMedia
            SmartCategory.TIMERS_ALARMS -> settings.categoryTimersAlarms
            SmartCategory.CHAT_MESSAGES -> settings.categoryChatMessages
            SmartCategory.UPI_BANK -> settings.categoryUpiBank
            SmartCategory.OTPS -> settings.categoryOtps
            SmartCategory.DELIVERY_RIDES -> settings.categoryDeliveryRides
            SmartCategory.DOWNLOADS -> settings.categoryDownloads
            SmartCategory.SYSTEM_EVENTS -> settings.categorySystemEvents
        }

    /**
     * Evaluates the minute-precision Quiet / DND schedule window (supports overnight wrap,
     * e.g., `23:00` → `07:30`).
     */
    fun isInQuietHours(settings: CalibrationSettings, calendar: Calendar = Calendar.getInstance()): Boolean {
        if (!settings.sleepModeEnabled) return false
        val currentMin = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        val startMin = settings.sleepStartHour.coerceIn(0, 23) * 60 + settings.sleepStartMinute.coerceIn(0, 59)
        val endMin = settings.sleepEndHour.coerceIn(0, 23) * 60 + settings.sleepEndMinute.coerceIn(0, 59)
        return when {
            startMin == endMin -> false
            startMin < endMin -> currentMin in startMin until endMin
            else -> currentMin >= startMin || currentMin < endMin
        }
    }

    /**
     * Determines whether the overlay should auto-hide right now based on user Auto-Hide rules.
     */
    fun shouldAutoHide(
        isLandscape: Boolean,
        isCameraActive: Boolean,
        isLockscreen: Boolean,
        isAodOrScreenOff: Boolean,
        settings: CalibrationSettings,
    ): Boolean {
        if (isLandscape && settings.fullscreenAutoHide) return true
        if (isCameraActive && settings.autoHideCameraApp) return true
        if (isLockscreen && settings.autoHideLockscreen) return true
        if (isAodOrScreenOff && settings.autoHideAod) return true
        return false
    }

    /**
     * Normalizes a user-entered keyword before storing it in DataStore.
     */
    fun normalizeKeyword(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").lowercase()

    fun formatTime(hour: Int, minute: Int): String =
        "%02d:%02d".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    private fun blockedKeywordRegex(keywords: Set<String>): Regex? {
        if (keywords.isEmpty()) return null
        synchronized(keywordLock) {
            if (keywords == lastBlockedSource) return cachedBlockedRegex
            lastBlockedSource = keywords.toSet()
            cachedBlockedRegex = compileKeywordRegex(lastBlockedSource)
            return cachedBlockedRegex
        }
    }

    private fun allowedKeywordRegex(keywords: Set<String>): Regex? {
        if (keywords.isEmpty()) return null
        synchronized(keywordLock) {
            if (keywords == lastAllowedSource) return cachedAllowedRegex
            lastAllowedSource = keywords.toSet()
            cachedAllowedRegex = compileKeywordRegex(lastAllowedSource)
            return cachedAllowedRegex
        }
    }

    private fun compileKeywordRegex(keywords: Set<String>): Regex? {
        val cleaned = keywords
            .map { normalizeKeyword(it) }
            .filter { it.isNotBlank() }
            .distinct()
        if (cleaned.isEmpty()) return null
        val pattern = cleaned.joinToString(separator = "|") { Regex.escape(it) }
        return runCatching {
            Regex("(?i)(?:$pattern)")
        }.getOrNull()
    }

    private fun drawableToImageBitmap(drawable: Drawable, targetPx: Int): ImageBitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width <= targetPx && src.height <= targetPx) {
                return src.asImageBitmap()
            }
            return Bitmap.createScaledBitmap(src, targetPx, targetPx, true).asImageBitmap()
        }
        val bitmap = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap.asImageBitmap()
    }
}
