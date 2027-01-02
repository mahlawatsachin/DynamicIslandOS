package com.islandos.app.data

import android.os.Handler
import android.os.Looper
import com.islandos.app.model.ActivityType
import com.islandos.app.model.IslandActivity
import com.islandos.app.model.IslandState
import com.islandos.app.model.RippleKind
import com.islandos.app.model.RippleTrigger
import com.islandos.app.model.TelemetrySnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Singleton state repository managing active Dynamic Island activities,
 * priority ordering (with Commute Lock override), automatic dismissal for transient events,
 * ripple triggers, detachable floating chip state, live telemetry, and adaptive 1h muting.
 */
object IslandStateRepository {

    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val autoDismissRunnables = HashMap<String, Runnable>()
    private val mutedPackagesUntilMs = HashMap<String, Long>()

    private var nextOrder: Long = 0L
    private var nextRippleId: Long = 0L
    private val entries = LinkedHashMap<String, OrderedEntry>()

    private var expandedActivityId: String? = null
    private var pinnedPrimaryId: String? = null

    @Volatile
    private var commuteLockActive: Boolean = false

    @Volatile
    private var pinnedPriorityPackages: Set<String> = emptySet()

    private val _state = MutableStateFlow<IslandState>(IslandState.Idle)
    val state: StateFlow<IslandState> = _state.asStateFlow()

    private val _activeActivities = MutableStateFlow<List<IslandActivity>>(emptyList())
    val activeActivities: StateFlow<List<IslandActivity>> = _activeActivities.asStateFlow()

    private val _rippleTrigger = MutableStateFlow(RippleTrigger())
    val rippleTrigger: StateFlow<RippleTrigger> = _rippleTrigger.asStateFlow()

    private val _detachedChip = MutableStateFlow<IslandActivity?>(null)
    val detachedChip: StateFlow<IslandActivity?> = _detachedChip.asStateFlow()

    private val _telemetry = MutableStateFlow(TelemetrySnapshot())
    val telemetry: StateFlow<TelemetrySnapshot> = _telemetry.asStateFlow()

    private val _mutedPackages = MutableStateFlow<Map<String, Long>>(emptyMap())
    val mutedPackages: StateFlow<Map<String, Long>> = _mutedPackages.asStateFlow()

    private val ridePackages = setOf(
        "com.google.android.apps.maps",
        "com.ubercab",
        "com.rapido.passenger",
        "com.olacabs.customer",
        "com.waze",
        "com.mmi.maps",
    )

    private data class OrderedEntry(
        val activity: IslandActivity,
        val order: Long,
    )

    private fun priorityOf(activity: IslandActivity): Int {
        val type = activity.type
        if (commuteLockActive && type != ActivityType.CALL) {
            if (type == ActivityType.NAVIGATION || ridePackages.contains(activity.packageName)) {
                return 18
            }
        }
        if (type != ActivityType.CALL &&
            activity.packageName.isNotBlank() &&
            pinnedPriorityPackages.contains(activity.packageName)
        ) {
            return 17
        }
        return when (type) {
            ActivityType.CALL -> 20
            ActivityType.MINDSPACE -> 17
            ActivityType.THERMAL -> 16
            ActivityType.OTP -> 15
            ActivityType.UPI -> 14
            ActivityType.MEETING -> 13
            ActivityType.RINGER -> 12
            ActivityType.VOLUME -> 11
            ActivityType.AUDIO_DEVICE -> 10
            ActivityType.BATTERY -> 9
            ActivityType.CONNECTIVITY -> 8
            ActivityType.CLIPBOARD -> 7
            ActivityType.TIMER -> 6
            ActivityType.RECORDING -> 5
            ActivityType.NAVIGATION -> 4
            ActivityType.PRIVACY -> 4
            ActivityType.SPEED -> 3
            ActivityType.FLASHLIGHT -> 3
            ActivityType.MEDIA -> 2
            ActivityType.DELIVERY -> 1
            ActivityType.ALERT -> 0
        }
    }

    fun setCommuteLockEnabled(enabled: Boolean) {
        synchronized(lock) {
            if (commuteLockActive != enabled) {
                commuteLockActive = enabled
                recomputeLocked()
            }
        }
    }

    fun setPinnedPriorityPackages(packages: Set<String>) {
        synchronized(lock) {
            if (pinnedPriorityPackages != packages) {
                pinnedPriorityPackages = packages
                recomputeLocked()
            }
        }
    }

    fun updateTelemetry(snapshot: TelemetrySnapshot) {
        _telemetry.value = snapshot
    }

    fun triggerRipple(kind: RippleKind) {
        if (kind == RippleKind.NONE) return
        synchronized(lock) {
            nextRippleId += 1L
            _rippleTrigger.value = RippleTrigger(id = nextRippleId, kind = kind)
        }
    }

    fun mutePackage(packageName: String, durationMs: Long = 3_600_000L) {
        if (packageName.isBlank()) return
        synchronized(lock) {
            mutedPackagesUntilMs[packageName] = System.currentTimeMillis() + durationMs
            pruneExpiredMutesLocked()
            val idsToRemove = entries.values
                .filter { it.activity.packageName == packageName }
                .map { it.activity.id }
            idsToRemove.forEach { id ->
                cancelAutoDismissLocked(id)
                entries.remove(id)
                if (expandedActivityId == id) expandedActivityId = null
                if (pinnedPrimaryId == id) pinnedPrimaryId = null
            }
            recomputeLocked()
        }
    }

    fun unmutePackage(packageName: String) {
        if (packageName.isBlank()) return
        synchronized(lock) {
            if (mutedPackagesUntilMs.remove(packageName) != null) {
                _mutedPackages.value = HashMap(mutedPackagesUntilMs)
            }
        }
    }

    fun isPackageMuted(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        synchronized(lock) {
            val until = mutedPackagesUntilMs[packageName] ?: return false
            if (System.currentTimeMillis() >= until) {
                mutedPackagesUntilMs.remove(packageName)
                _mutedPackages.value = HashMap(mutedPackagesUntilMs)
                return false
            }
            return true
        }
    }

    fun remainingMuteMinutes(packageName: String): Int {
        if (packageName.isBlank()) return 0
        synchronized(lock) {
            val until = mutedPackagesUntilMs[packageName] ?: return 0
            val leftMs = until - System.currentTimeMillis()
            if (leftMs <= 0L) {
                mutedPackagesUntilMs.remove(packageName)
                _mutedPackages.value = HashMap(mutedPackagesUntilMs)
                return 0
            }
            return ((leftMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
        }
    }

    private fun pruneExpiredMutesLocked() {
        val now = System.currentTimeMillis()
        val iterator = mutedPackagesUntilMs.entries.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().value <= now) {
                iterator.remove()
            }
        }
        _mutedPackages.value = HashMap(mutedPackagesUntilMs)
    }

    fun detachActivity(activity: IslandActivity) {
        synchronized(lock) {
            _detachedChip.value = activity
            if (expandedActivityId == activity.id) {
                expandedActivityId = null
            }
            recomputeLocked()
        }
    }

    fun reattachDetachedChip() {
        val chip = _detachedChip.value ?: return
        _detachedChip.value = null
        pushActivity(chip, autoExpand = true)
    }

    fun clearDetachedChip() {
        _detachedChip.value = null
    }

    /**
     * Inserts or updates an activity. If [IslandActivity.autoDismissMs] is set,
     * the activity is automatically removed after that duration (resetting the timer on updates).
     */
    fun pushActivity(activity: IslandActivity, autoExpand: Boolean = false) {
        synchronized(lock) {
            val existing = entries[activity.id]
            val order = existing?.order ?: nextOrder++
            entries[activity.id] = OrderedEntry(activity = activity, order = order)
            if (autoExpand) {
                expandedActivityId = activity.id
            }
            if (_detachedChip.value?.id == activity.id) {
                _detachedChip.value = activity
            }
            scheduleAutoDismissLocked(activity.id, activity.autoDismissMs)
            recomputeLocked()
        }
    }

    fun removeActivity(id: String) {
        synchronized(lock) {
            cancelAutoDismissLocked(id)
            if (_detachedChip.value?.id == id) {
                _detachedChip.value = null
            }
            if (entries.remove(id) != null) {
                if (expandedActivityId == id) expandedActivityId = null
                if (pinnedPrimaryId == id) pinnedPrimaryId = null
                recomputeLocked()
            }
        }
    }

    fun removeByNotificationKey(notificationKey: String) {
        synchronized(lock) {
            val idsToRemove = entries.values
                .filter { it.activity.notificationKey == notificationKey }
                .map { it.activity.id }
            if (idsToRemove.isNotEmpty()) {
                idsToRemove.forEach { id ->
                    cancelAutoDismissLocked(id)
                    entries.remove(id)
                    if (expandedActivityId == id) expandedActivityId = null
                    if (pinnedPrimaryId == id) pinnedPrimaryId = null
                }
                recomputeLocked()
            }
        }
    }

    fun removeByType(type: ActivityType) {
        synchronized(lock) {
            val idsToRemove = entries.values
                .filter { it.activity.type == type }
                .map { it.activity.id }
            if (idsToRemove.isNotEmpty()) {
                idsToRemove.forEach { id ->
                    cancelAutoDismissLocked(id)
                    entries.remove(id)
                    if (expandedActivityId == id) expandedActivityId = null
                    if (pinnedPrimaryId == id) pinnedPrimaryId = null
                }
                recomputeLocked()
            }
        }
    }

    fun removeByPackageAndType(packageName: String, type: ActivityType) {
        synchronized(lock) {
            val idsToRemove = entries.values
                .filter { it.activity.packageName == packageName && it.activity.type == type }
                .map { it.activity.id }
            if (idsToRemove.isNotEmpty()) {
                idsToRemove.forEach { id ->
                    cancelAutoDismissLocked(id)
                    entries.remove(id)
                    if (expandedActivityId == id) expandedActivityId = null
                    if (pinnedPrimaryId == id) pinnedPrimaryId = null
                }
                recomputeLocked()
            }
        }
    }

    fun expand(activityId: String? = null) {
        synchronized(lock) {
            val sorted = sortedActivitiesLocked()
            if (sorted.isEmpty()) {
                expandedActivityId = null
            } else {
                val target = activityId?.let { id -> sorted.firstOrNull { it.id == id } }
                    ?: sorted.first()
                expandedActivityId = target.id
                if (target.autoDismissMs != null) {
                    scheduleAutoDismissLocked(target.id, maxOf(target.autoDismissMs, 10_000L))
                }
            }
            recomputeLocked()
        }
    }

    fun collapse() {
        synchronized(lock) {
            if (expandedActivityId != null) {
                expandedActivityId = null
                recomputeLocked()
            }
        }
    }

    fun toggleExpand(activityId: String? = null) {
        synchronized(lock) {
            if (entries.isEmpty()) return
            if (expandedActivityId != null) {
                expandedActivityId = null
            } else {
                val sorted = sortedActivitiesLocked()
                val target = activityId?.let { id -> sorted.firstOrNull { it.id == id } }
                    ?: sorted.first()
                expandedActivityId = target.id
                if (target.autoDismissMs != null) {
                    scheduleAutoDismissLocked(target.id, maxOf(target.autoDismissMs, 10_000L))
                }
            }
            recomputeLocked()
        }
    }

    /**
     * Cycles active primary notification forward or backward (for compact pill left/right swipe).
     */
    fun cycleActivity(forward: Boolean) {
        synchronized(lock) {
            val sorted = sortedActivitiesLocked()
            if (sorted.size < 2) return
            val nextIdx = if (forward) 1 else sorted.lastIndex
            pinnedPrimaryId = sorted[nextIdx].id
            if (expandedActivityId != null) {
                expandedActivityId = sorted[nextIdx].id
            }
            recomputeLocked()
        }
    }

    fun promoteSecondary() {
        synchronized(lock) {
            val sorted = sortedActivitiesLocked()
            if (sorted.size >= 2) {
                val currentSecondary = sorted[1]
                pinnedPrimaryId = currentSecondary.id
                expandedActivityId = currentSecondary.id
                recomputeLocked()
            }
        }
    }

    fun clearAll() {
        synchronized(lock) {
            autoDismissRunnables.values.forEach { mainHandler.removeCallbacks(it) }
            autoDismissRunnables.clear()
            entries.clear()
            expandedActivityId = null
            pinnedPrimaryId = null
            _detachedChip.value = null
            recomputeLocked()
        }
    }

    fun setMediaPlaying(id: String, isPlaying: Boolean) {
        synchronized(lock) {
            val entry = entries[id] ?: return
            entries[id] = entry.copy(activity = entry.activity.copy(isPlaying = isPlaying))
            recomputeLocked()
        }
    }

    fun setMediaPosition(id: String, positionMs: Long) {
        synchronized(lock) {
            val entry = entries[id] ?: return
            val duration = entry.activity.durationMs
            val clamped = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
            val progress = if (duration > 0L) clamped.toFloat() / duration.toFloat() else entry.activity.progress
            entries[id] = entry.copy(
                activity = entry.activity.copy(
                    positionMs = clamped,
                    progress = progress,
                )
            )
            recomputeLocked()
        }
    }

    fun markCallAnswered(id: String) {
        synchronized(lock) {
            val entry = entries[id] ?: return
            entries[id] = entry.copy(
                activity = entry.activity.copy(
                    isIncomingCall = false,
                    subtitle = "Connected",
                    startedAtMs = System.currentTimeMillis(),
                )
            )
            recomputeLocked()
        }
    }

    private fun scheduleAutoDismissLocked(id: String, delayMs: Long?) {
        cancelAutoDismissLocked(id)
        if (delayMs == null || delayMs <= 0L) return
        val runnable = Runnable { removeActivity(id) }
        autoDismissRunnables[id] = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelAutoDismissLocked(id: String) {
        val existing = autoDismissRunnables.remove(id) ?: return
        mainHandler.removeCallbacks(existing)
    }

    private fun sortedActivitiesLocked(): List<IslandActivity> {
        val base = entries.values
            .sortedWith(
                compareByDescending<OrderedEntry> { priorityOf(it.activity) }
                    .thenBy { it.order }
            )
            .map { it.activity }

        val pinned = pinnedPrimaryId
        if (pinned != null && base.size >= 2) {
            val idx = base.indexOfFirst { it.id == pinned }
            if (idx > 0 && priorityOf(base[idx]) < 20) {
                val reordered = base.toMutableList()
                val item = reordered.removeAt(idx)
                reordered.add(0, item)
                return reordered
            }
        }
        return base
    }

    private fun recomputeLocked() {
        val sorted = sortedActivitiesLocked()
        _activeActivities.value = sorted

        val nextState = when {
            sorted.isEmpty() -> {
                expandedActivityId = null
                pinnedPrimaryId = null
                IslandState.Idle
            }

            expandedActivityId != null -> {
                val expanded = sorted.firstOrNull { it.id == expandedActivityId }
                    ?: sorted.first().also { expandedActivityId = it.id }
                val secondary = sorted.firstOrNull { it.id != expanded.id }
                IslandState.Expanded(activity = expanded, secondary = secondary)
            }

            sorted.size >= 2 -> {
                IslandState.Split(primary = sorted[0], secondary = sorted[1])
            }

            else -> {
                IslandState.Compact(activity = sorted[0])
            }
        }
        _state.value = nextState
    }
}
