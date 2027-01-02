package com.islandos.app.service

import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import com.islandos.app.bridge.MindSpaceBridge
import com.islandos.app.data.IslandStateRepository
import com.islandos.app.intelligence.MessageGrouper
import com.islandos.app.model.ActivityType
import com.islandos.app.model.IdleCutoutShortcut
import com.islandos.app.model.IslandActivity
import com.islandos.app.model.RippleKind
import com.islandos.app.ui.MainActivity
import java.util.concurrent.ConcurrentHashMap

/**
 * Decouples Compose UI actions from live Android services (`MediaController`
 * transport controls & seeking, `RemoteInput` quick replies, flashlight toggle,
 * OTP/PNR/clipboard copy, URL opening, audio output switcher, and MindSpace Bridge).
 */
object IslandActionBridge {

    interface MediaControlDelegate {
        fun playPause()
        fun skipNext()
        fun skipPrev()
        fun seekTo(positionMs: Long)
    }

    interface FlashlightDelegate {
        fun turnOffTorch()
        fun toggleTorch()
    }

    data class ReplyActionTarget(
        val pendingIntent: PendingIntent,
        val remoteInput: RemoteInput,
    )

    @Volatile
    private var mediaDelegate: MediaControlDelegate? = null

    @Volatile
    private var flashlightDelegate: FlashlightDelegate? = null

    private val answerIntents = ConcurrentHashMap<String, PendingIntent>()
    private val declineIntents = ConcurrentHashMap<String, PendingIntent>()
    private val contentIntents = ConcurrentHashMap<String, PendingIntent>()
    private val replyTargets = ConcurrentHashMap<String, ReplyActionTarget>()

    fun registerMediaDelegate(delegate: MediaControlDelegate?) {
        mediaDelegate = delegate
    }

    fun registerFlashlightDelegate(delegate: FlashlightDelegate?) {
        flashlightDelegate = delegate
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

    fun registerReplyTarget(activityId: String, target: ReplyActionTarget?) {
        if (target != null) replyTargets[activityId] = target else replyTargets.remove(activityId)
    }

    fun clearActivityIntents(activityId: String) {
        answerIntents.remove(activityId)
        declineIntents.remove(activityId)
        contentIntents.remove(activityId)
        replyTargets.remove(activityId)
    }

    fun onPlayPause(activity: IslandActivity) {
        IslandStateRepository.triggerRipple(RippleKind.ACTION)
        val delegate = mediaDelegate
        if (delegate != null && activity.id.startsWith("media:")) {
            delegate.playPause()
        } else {
            IslandStateRepository.setMediaPlaying(activity.id, !activity.isPlaying)
        }
    }

    fun onSkipNext(activity: IslandActivity) {
        IslandStateRepository.triggerRipple(RippleKind.ACTION)
        if (activity.id.startsWith("media:")) {
            mediaDelegate?.skipNext()
        }
    }

    fun onSkipPrev(activity: IslandActivity) {
        IslandStateRepository.triggerRipple(RippleKind.ACTION)
        if (activity.id.startsWith("media:")) {
            mediaDelegate?.skipPrev()
        }
    }

    fun onSeekMedia(activity: IslandActivity, positionMs: Long) {
        val delegate = mediaDelegate
        if (delegate != null && activity.id.startsWith("media:")) {
            delegate.seekTo(positionMs)
        }
        IslandStateRepository.setMediaPosition(activity.id, positionMs)
    }

    fun onOpenAudioOutputSwitcher(context: Context) {
        IslandStateRepository.triggerRipple(RippleKind.ACTION)
        val intents = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(Intent(Settings.Panel.ACTION_VOLUME))
            }
            add(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            add(Intent(Settings.ACTION_SOUND_SETTINGS))
        }
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) {
                IslandStateRepository.collapse()
                return
            }
        }
    }

    fun onAnswerCall(activity: IslandActivity) {
        IslandStateRepository.triggerRipple(RippleKind.ACTION)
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

    fun onCopyOtp(context: Context, activity: IslandActivity) {
        val code = activity.otpCode ?: return
        copyText(context, "OTP", code, "OTP $code copied")
        IslandStateRepository.triggerRipple(RippleKind.ACTION)
        IslandStateRepository.removeActivity(activity.id)
        clearActivityIntents(activity.id)
    }

    fun onCopyTracking(context: Context, activity: IslandActivity) {
        val tracking = activity.trackingId ?: return
        copyText(context, "Tracking", tracking, "Copied $tracking")
        IslandStateRepository.triggerRipple(RippleKind.ACTION)
    }

    fun onCopyClipboard(context: Context, text: String, label: String = "Clipboard") {
        copyText(context, label, text, "Copied")
        IslandStateRepository.triggerRipple(RippleKind.ACTION)
    }

    fun onOpenUrl(context: Context, url: String?) {
        val safeUrl = url?.takeIf { it.startsWith("http://") || it.startsWith("https://") } ?: return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
        IslandStateRepository.collapse()
    }

    fun onShareText(context: Context, text: String?) {
        if (text.isNullOrBlank()) return
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(share, "Share").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
        IslandStateRepository.collapse()
    }

    fun onQuickReply(context: Context, activity: IslandActivity, replyText: String) {
        IslandStateRepository.triggerRipple(RippleKind.ACTION)
        val target = replyTargets[activity.id]
        if (target != null) {
            val fillIn = Intent()
            val results = Bundle().apply {
                putCharSequence(target.remoteInput.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(arrayOf(target.remoteInput), fillIn, results)
            val sent = runCatching {
                target.pendingIntent.send(context, 0, fillIn)
                true
            }.getOrDefault(false)
            if (sent) {
                Toast.makeText(context, "Sent: $replyText", Toast.LENGTH_SHORT).show()
                IslandStateRepository.removeActivity(activity.id)
                clearActivityIntents(activity.id)
                return
            }
        }
        // Graceful fallback when notification has no RemoteInput attached (e.g. mock trigger)
        Toast.makeText(context, "Reply queued: $replyText", Toast.LENGTH_SHORT).show()
        IslandStateRepository.collapse()
    }

    fun onMutePackage1h(context: Context, activity: IslandActivity) {
        if (activity.packageName.isNotBlank()) {
            IslandStateRepository.mutePackage(activity.packageName, 3_600_000L)
            MessageGrouper.clearPackage(activity.packageName)
            Toast.makeText(context, "Muted for 1 hour", Toast.LENGTH_SHORT).show()
        } else {
            IslandStateRepository.removeActivity(activity.id)
        }
    }

    fun onSaveToMindSpace(
        context: Context,
        activity: IslandActivity,
        defaultFolder: String = "Ideas & Voice",
    ) {
        MindSpaceBridge.saveActivity(context, activity, defaultFolder)
    }

    fun onTurnOffFlashlight(activity: IslandActivity) {
        val delegate = flashlightDelegate
        if (delegate != null && !activity.id.startsWith("mock:")) {
            delegate.turnOffTorch()
        }
        IslandStateRepository.removeActivity(activity.id)
    }

    fun onExecuteIdleShortcut(
        context: Context,
        shortcut: IdleCutoutShortcut,
        defaultMindSpaceFolder: String,
    ) {
        when (shortcut) {
            IdleCutoutShortcut.NONE -> Unit
            IdleCutoutShortcut.OPEN_APP -> {
                val launch = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                runCatching { context.startActivity(launch) }
            }
            IdleCutoutShortcut.TOGGLE_TORCH -> {
                IslandStateRepository.triggerRipple(RippleKind.ACTION)
                flashlightDelegate?.toggleTorch()
            }
            IdleCutoutShortcut.QUICK_DROP -> {
                MindSpaceBridge.launchQuickBrainDrop(context, defaultMindSpaceFolder)
            }
            IdleCutoutShortcut.TOGGLE_MUTE -> {
                val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                if (audio != null) {
                    val next = if (audio.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                        AudioManager.RINGER_MODE_VIBRATE
                    } else {
                        AudioManager.RINGER_MODE_NORMAL
                    }
                    runCatching { audio.ringerMode = next }
                    IslandStateRepository.triggerRipple(RippleKind.ACTION)
                }
            }
        }
    }

    fun onDismiss(activity: IslandActivity) {
        when (activity.type) {
            ActivityType.CALL -> {
                onDeclineCall(activity)
                return
            }

            ActivityType.FLASHLIGHT -> {
                onTurnOffFlashlight(activity)
                return
            }

            else -> {
                activity.groupKey?.let { MessageGrouper.clearGroup(it) }
                IslandStateRepository.removeActivity(activity.id)
                clearActivityIntents(activity.id)
            }
        }
    }

    fun onOpenSourceApp(context: Context, activity: IslandActivity) {
        val meeting = activity.meetingUrl
        if (!meeting.isNullOrBlank()) {
            onOpenUrl(context, meeting)
            return
        }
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

    private fun copyText(context: Context, label: String, text: String, toastMessage: String) {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
            Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
        }
    }

    private fun trySend(intent: PendingIntent): Boolean = runCatching {
        intent.send()
        true
    }.getOrDefault(false)
}
