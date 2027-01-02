package com.islandos.app.extras

import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.islandos.app.data.CalibrationStore
import com.islandos.app.service.IslandOverlayService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Quick Settings shade tile offering 1-tap Pause / Resume of the Dynamic Island overlay.
 */
class IslandTileService : TileService() {

    private var tileScope: CoroutineScope? = null

    override fun onStartListening() {
        super.onStartListening()
        refreshTile(IslandOverlayService.isRunning.value)
    }

    override fun onClick() {
        super.onClick()
        val running = IslandOverlayService.isRunning.value
        val store = CalibrationStore(applicationContext)
        tileScope?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { tileScope = it }

        if (running) {
            scope.launch { store.setEnabled(false) }
            IslandOverlayService.stop(applicationContext)
            refreshTile(false)
        } else {
            val canDraw = runCatching { Settings.canDrawOverlays(this) }.getOrDefault(false)
            if (!canDraw) {
                refreshTile(false)
                return
            }
            scope.launch { store.setEnabled(true) }
            runCatching { IslandOverlayService.start(applicationContext) }
            refreshTile(true)
        }
    }

    override fun onDestroy() {
        tileScope?.cancel()
        tileScope = null
        super.onDestroy()
    }

    private fun refreshTile(active: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Dynamic Island"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (active) "Active" else "Paused"
        }
        tile.updateTile()
    }
}
