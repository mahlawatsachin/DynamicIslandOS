package com.islandos.app.bridge

import android.content.Context
import android.content.Intent
import com.islandos.app.data.IslandStateRepository
import com.islandos.app.intelligence.SmartActionExtractor
import com.islandos.app.model.ActivityType
import com.islandos.app.model.IslandActivity
import com.islandos.app.model.RippleKind

/**
 * Companion ecosystem bridge connecting DynamicIslandOS to **MindSpace**.
 * Dispatches `com.mindspace.ACTION_SAVE_ITEM` (with fallback to Android's share sheet)
 * and renders a 1.5-second confirmation ripple pill.
 */
object MindSpaceBridge {

    const val ACTION_SAVE_ITEM = "com.mindspace.ACTION_SAVE_ITEM"
    const val SOURCE_NAME = "DynamicIslandOS"

    val FOLDERS = listOf(
        "Events",
        "Travel",
        "Bills & Receipts",
        "Ideas & Voice",
        "Links & Reading",
        "Shopping",
        "Documents",
        "Prompt and repository",
    )

    /**
     * Suggests the best MindSpace folder based on activity type and extracted content.
     */
    fun suggestFolder(activity: IslandActivity, defaultFolder: String = "Ideas & Voice"): String {
        activity.mindSpaceFolderHint?.takeIf { it in FOLDERS }?.let { return it }
        return when (activity.type) {
            ActivityType.UPI -> "Bills & Receipts"
            ActivityType.MEETING -> "Events"
            ActivityType.NAVIGATION -> "Travel"
            ActivityType.DELIVERY -> "Shopping"
            ActivityType.RECORDING -> "Ideas & Voice"
            ActivityType.CLIPBOARD -> {
                val clip = activity.clipboardText.orEmpty()
                when {
                    SmartActionExtractor.isPromptOrRepo(clip) -> "Prompt and repository"
                    SmartActionExtractor.extractMeetingUrl(clip) != null -> "Events"
                    SmartActionExtractor.extractFirstUrl(clip) != null -> "Links & Reading"
                    else -> defaultFolder
                }
            }
            else -> {
                val combined = "${activity.title} ${activity.subtitle} ${activity.url.orEmpty()}"
                when {
                    activity.upiAmount != null -> "Bills & Receipts"
                    activity.meetingUrl != null -> "Events"
                    activity.trackingId != null -> if (combined.contains("pnr", true) || combined.contains("flight", true) || combined.contains("train", true)) "Travel" else "Shopping"
                    SmartActionExtractor.isPromptOrRepo(combined) -> "Prompt and repository"
                    activity.url != null -> "Links & Reading"
                    else -> defaultFolder
                }
            }
        }
    }

    /**
     * Saves an item into MindSpace via explicit local broadcast/intent, falling back
     * to Android `ACTION_SEND` if MindSpace is not installed on the device.
     */
    fun saveItem(
        context: Context,
        title: String,
        content: String,
        url: String? = null,
        targetFolder: String = "Ideas & Voice",
    ) {
        val folder = if (targetFolder in FOLDERS) targetFolder else "Ideas & Voice"
        val saveIntent = Intent(ACTION_SAVE_ITEM).apply {
            putExtra("title", title)
            putExtra("content", content)
            putExtra("url", url.orEmpty())
            putExtra("targetFolder", folder)
            putExtra("source", SOURCE_NAME)
        }

        val pm = context.packageManager
        val hasBroadcastReceiver = runCatching {
            pm.queryBroadcastReceivers(saveIntent, 0).isNotEmpty()
        }.getOrDefault(false)
        val hasActivityHandler = runCatching {
            pm.queryIntentActivities(saveIntent, 0).isNotEmpty()
        }.getOrDefault(false)

        when {
            hasBroadcastReceiver -> {
                runCatching { context.sendBroadcast(saveIntent) }
            }
            hasActivityHandler -> {
                saveIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(saveIntent) }
            }
            else -> {
                val shareBody = buildString {
                    if (title.isNotBlank()) appendLine(title)
                    if (content.isNotBlank()) appendLine(content)
                    if (!url.isNullOrBlank()) appendLine(url)
                    append("\n[MindSpace: $folder]")
                }.trim()
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, title.ifBlank { "Saved from DynamicIslandOS" })
                    putExtra(Intent.EXTRA_TEXT, shareBody)
                }
                val chooser = Intent.createChooser(shareIntent, "Save to MindSpace ($folder)").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(chooser) }
            }
        }

        showSavedConfirmation(folder)
    }

    fun saveActivity(
        context: Context,
        activity: IslandActivity,
        defaultFolder: String = "Ideas & Voice",
    ) {
        val folder = suggestFolder(activity, defaultFolder)
        val url = activity.meetingUrl ?: activity.url ?: SmartActionExtractor.extractFirstUrl(
            activity.clipboardText ?: activity.subtitle
        )
        val content = activity.clipboardText ?: activity.trackingId ?: activity.subtitle
        saveItem(
            context = context,
            title = activity.title,
            content = content,
            url = url,
            targetFolder = folder,
        )
    }

    fun showSavedConfirmation(folder: String) {
        IslandStateRepository.triggerRipple(RippleKind.MINDSPACE_SAVED)
        IslandStateRepository.pushActivity(
            IslandActivity(
                id = "bridge:mindspace",
                type = ActivityType.MINDSPACE,
                title = "Saved to $folder ✓",
                subtitle = "MindSpace Bridge",
                savedFolder = folder,
                autoDismissMs = 1_500L,
            )
        )
    }

    fun launchQuickBrainDrop(context: Context, defaultFolder: String = "Ideas & Voice") {
        val intent = Intent(context, QuickBrainDropActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(QuickBrainDropActivity.EXTRA_FOLDER, defaultFolder)
        }
        runCatching { context.startActivity(intent) }
    }
}
