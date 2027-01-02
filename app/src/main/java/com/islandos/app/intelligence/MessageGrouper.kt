package com.islandos.app.intelligence

import java.util.concurrent.ConcurrentHashMap

/**
 * Groups rapid notifications from the same `packageName` + conversation title into
 * a single Dynamic Island pill with a live badge counter (`+N messages`).
 */
object MessageGrouper {

    private const val GROUP_WINDOW_MS = 120_000L

    data class GroupSnapshot(
        val groupKey: String,
        val count: Int,
        val latestTitle: String,
        val latestText: String,
    )

    private data class GroupEntry(
        val count: Int,
        val lastTimestampMs: Long,
        val latestTitle: String,
        val latestText: String,
    )

    private val groups = ConcurrentHashMap<String, GroupEntry>()

    fun recordMessage(packageName: String, conversationTitle: String, text: String): GroupSnapshot {
        val normalizedTitle = conversationTitle.trim().lowercase().ifBlank { "general" }
        val key = "grp:$packageName:$normalizedTitle"
        val now = System.currentTimeMillis()
        val prev = groups[key]
        val nextCount = if (prev != null && (now - prev.lastTimestampMs) <= GROUP_WINDOW_MS) {
            prev.count + 1
        } else {
            1
        }
        groups[key] = GroupEntry(
            count = nextCount,
            lastTimestampMs = now,
            latestTitle = conversationTitle.ifBlank { "Message" },
            latestText = text,
        )
        return GroupSnapshot(
            groupKey = key,
            count = nextCount,
            latestTitle = conversationTitle.ifBlank { "Message" },
            latestText = text,
        )
    }

    fun clearGroup(groupKey: String) {
        groups.remove(groupKey)
    }

    fun clearPackage(packageName: String) {
        val prefix = "grp:$packageName:"
        groups.keys.removeAll { it.startsWith(prefix) }
    }
}
