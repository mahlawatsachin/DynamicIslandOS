package com.islandos.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.islandos.app.data.CalibrationStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Restarts [IslandOverlayService] after reboot or app upgrade if the user left it enabled
 * and overlay permission is still granted (OriginOS 6 persistence hardening).
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching {
                    val store = CalibrationStore(context.applicationContext)
                    val settings = store.settings.first()
                    if (settings.isEnabled && Settings.canDrawOverlays(context)) {
                        IslandOverlayService.start(context.applicationContext)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
