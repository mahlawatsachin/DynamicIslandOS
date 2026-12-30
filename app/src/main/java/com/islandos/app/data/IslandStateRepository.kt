package com.islandos.app.data

import android.os.Handler
import android.os.Looper
import com.islandos.app.model.ActivityType
import com.islandos.app.model.IslandActivity
import com.islandos.app.model.IslandState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Singleton state repository managing active Dynamic Island activities,
 * priority ordering (`CALL > OTP > RINGER/VOLUME/AUDIO_DEVICE/BATTERY/CONNECTIVITY > TIMER > RECORDING > FLASHLIGHT > MEDIA > DELIVERY > ALERT`),
 * automatic dismissal for transient Android system events, and the 4-state presentation machine.
 */
object IslandStateRepository {

    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val autoDismissRunnables = HashMap<String, Runnable>()

    // Insertion order tracker used as deterministic tie-breaker.
    private var nextOrder: Long = 0L
    private val entries = LinkedHashMap<String, OrderedEntry>()

    private var expandedActivityId: String? = null
    private var pinnedPrimaryId: String? = null

    private val _state = MutableStateFlow<IslandState>(IslandState.Idle)
    val state: StateFlow<IslandState> = _state.asStateFlow()

    private val _activeActivities = MutableStateFlow<List<IslandActivity>>(emptyList())
    val activeActivities: StateFlow<List<IslandActivity>> = _activeActivities.asStateFlow()

    private data class OrderedEntry(
        val activity: IslandActivity,
        val order: Long,
    )

    private fun priorityOf(type: ActivityType): Int = when (type) {
        ActivityType.CALL -> 11
        ActivityType.OTP -> 10
        ActivityType.RINGER -> 9
        ActivityType.VOLUME -> 9
        ActivityType.AUDIO_DEVICE -> 8
        ActivityType.BATTERY -> 8
        ActivityType.CONNECTIVITY -> 7
        ActivityType.TIMER -> 6
        ActivityType.RECORDING -> 5
        ActivityType.NAVIGATION -> 4
        ActivityType.FLASHLIGHT -> 3
        ActivityType.MEDIA -> 2
        ActivityType.DELIVERY -> 1
        ActivityType.ALERT -> 0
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
            scheduleAutoDismissLocked(activity.id, activity.autoDismissMs)
            recomputeLocked()
        }
    }

    /**
     * Removes an activity by its [id] and recomputes the presentation state.
     */
    fun removeActivity(id: String) {
        synchronized(lock) {
            cancelAutoDismissLocked(id)
            if (entries.remove(id) != null) {
                if (expandedActivityId == id) expandedActivityId = null
                if (pinnedPrimaryId == id) pinnedPrimaryId = null
                recomputeLocked()
            }
        }
    }

    /**
     * Removes any activity backed by the specified system notification key.
     */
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

    /**
     * Removes all activities matching a given [type].
     */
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

    /**
     * Removes all activities originating from a given [packageName] and [type].
     */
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

    /**
     * Expands the specified activity (or the highest-priority activity if null).
     */
    fun expand(activityId: String? = null) {
        synchronized(lock) {
            val sorted = sortedActivitiesLocked()
            if (sorted.isEmpty()) {
                expandedActivityId = null
            } else {
                val target = activityId?.let { id -> sorted.firstOrNull { it.id == id } }
                    ?: sorted.first()
                expandedActivityId = target.id
                // Pause auto-dismiss while the user inspects an expanded card.
                if (target.autoDismissMs != null) {
                    scheduleAutoDismissLocked(target.id, maxOf(target.autoDismissMs, 10_000L))
                }
            }
            recomputeLocked()
        }
    }

    /**
     * Collapses from [IslandState.Expanded] back to [IslandState.Split],
     * [IslandState.Compact], or [IslandState.Idle].
     */
    fun collapse() {
        synchronized(lock) {
            if (expandedActivityId != null) {
                expandedActivityId = null
                recomputeLocked()
            }
        }
    }

    /**
     * Toggles between Expanded and Compact/Split states.
     */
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
     * Promotes the secondary Split bubble to primary so users can inspect it directly.
     */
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

    /**
     * Clears all active activities and returns to [IslandState.Idle].
     */
    fun clearAll() {
        synchronized(lock) {
            autoDismissRunnables.values.forEach { mainHandler.removeCallbacks(it) }
            autoDismissRunnables.clear()
            entries.clear()
            expandedActivityId = null
            pinnedPrimaryId = null
            recomputeLocked()
        }
    }

    /**
     * Updates playback state of a media activity locally (e.g. optimistic UI feedback).
     */
    fun setMediaPlaying(id: String, isPlaying: Boolean) {
        synchronized(lock) {
            val entry = entries[id] ?: return
            entries[id] = entry.copy(activity = entry.activity.copy(isPlaying = isPlaying))
            recomputeLocked()
        }
    }

    /**
     * Answers an incoming call activity locally if no real PendingIntent handled it.
     */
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
                compareByDescending<OrderedEntry> { priorityOf(it.activity.type) }
                    .thenBy { it.order }
            )
            .map { it.activity }

        val pinned = pinnedPrimaryId
        if (pinned != null && base.size >= 2) {
            val idx = base.indexOfFirst { it.id == pinned }
            if (idx > 0 && priorityOf(base[idx].type) >= priorityOf(base[0].type) - 3) {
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
