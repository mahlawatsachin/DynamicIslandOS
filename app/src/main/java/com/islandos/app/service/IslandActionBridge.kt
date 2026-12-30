package com.islandos.app.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.islandos.app.data.IslandStateRepository
import com.islandos.app.model.ActivityType
import com.islandos.app.model.IslandActivity
import java.util.concurrent.ConcurrentHashMap

/**
 * Decouples Compose UI actions from live Android services (`MediaController`
 * transport controls and notification `PendingIntent`s).
 */
object IslandActionBridge {

    interface MediaControlDelegate {
        fun playPause()
        fun skipNext()
        fun skipPrev()
    }

    @Volatile
    private var mediaDelegate: MediaControlDelegate? = null

    private val answerIntents = ConcurrentHashMap<String, PendingIntent>()
    private val declineIntents = ConcurrentHashMap<String, PendingIntent>()
    private val contentIntents = ConcurrentHashMap<String, PendingIntent>()

    fun registerMediaDelegate(delegate: MediaControlDelegate?) {
        mediaDelegate = delegate
    }

    fun registerCallIntents(
        activityId: String,
        answer: PendingIntent?,
        decline: PendingIntent?,
    ) {
        if (answer != null) answerIntents[activityId] = answer else answerIntents.remove(activityId)
        if (decline != null) declineIntents[activityId] = decline else declineIntents.remove(activityId)
    }

    fun registerContentIntent(activityId: String, intent: PendingIntent?) {
        if (intent != null) contentIntents[activityId] = intent else contentIntents.remove(activityId)
    }

    fun clearActivityIntents(activityId: String) {
        answerIntents.remove(activityId)
        declineIntents.remove(activityId)
        contentIntents.remove(activityId)
    }

    fun onPlayPause(activity: IslandActivity) {
        val delegate = mediaDelegate
        if (delegate != null && activity.id.startsWith("media:")) {
            delegate.playPause()
        } else {
            IslandStateRepository.setMediaPlaying(activity.id, !activity.isPlaying)
        }
    }

    fun onSkipNext(activity: IslandActivity) {
        if (activity.id.startsWith("media:")) {
            mediaDelegate?.skipNext()
        }
    }

    fun onSkipPrev(activity: IslandActivity) {
        if (activity.id.startsWith("media:")) {
            mediaDelegate?.skipPrev()
        }
    }

    fun onAnswerCall(activity: IslandActivity) {
        val intent = answerIntents[activity.id]
        if (intent != null) {
            trySend(intent)
        } else {
            IslandStateRepository.markCallAnswered(activity.id)
        }
    }

    fun onDeclineCall(activity: IslandActivity) {
        val intent = declineIntents[activity.id]
        if (intent != null) {
            trySend(intent)
        }
        IslandStateRepository.removeActivity(activity.id)
        clearActivityIntents(activity.id)
    }

    fun onDismiss(activity: IslandActivity) {
        if (activity.type == ActivityType.CALL) {
            onDeclineCall(activity)
            return
        }
        IslandStateRepository.removeActivity(activity.id)
        clearActivityIntents(activity.id)
    }

    fun onOpenSourceApp(context: Context, activity: IslandActivity) {
        val pending = contentIntents[activity.id]
        if (pending != null && trySend(pending)) {
            IslandStateRepository.collapse()
            return
        }
        if (activity.packageName.isNotBlank()) {
            val launch = context.packageManager.getLaunchIntentForPackage(activity.packageName)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(launch) }
                IslandStateRepository.collapse()
            }
        }
    }

    private fun trySend(intent: PendingIntent): Boolean = runCatching {
        intent.send()
        true
    }.getOrDefault(false)
}
