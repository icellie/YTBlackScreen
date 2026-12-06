package com.example.ytblackscreen

import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.annotation.RequiresApi

@RequiresApi(Build.VERSION_CODES.N)
class BlackScreenTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Выдайте разрешение поверх окон в приложении", Toast.LENGTH_LONG).show()
            openAppSettings()
            return
        }

        val monitorService = YouTubeMonitorService.instance
        if (monitorService == null) {
            Toast.makeText(this, "Включите службу в Спец. возможностях", Toast.LENGTH_LONG).show()
            openAppSettings()
            return
        }

        if (monitorService.isBlackScreenActive()) {
            monitorService.disableBlackScreen()
        } else {
            collapseStatusBar()
            Handler(Looper.getMainLooper()).postDelayed({
                monitorService.enableBlackScreen()
            }, 300)
        }

        updateTileState()
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val isActive = YouTubeMonitorService.instance?.isBlackScreenActive() == true

        tile.state = if (isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (isActive) "Экран выключен" else "Черный экран YT"
        tile.updateTile()
    }

    private fun collapseStatusBar() {
        @Suppress("DEPRECATION")
        sendBroadcast(Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS))
    }

    private fun openAppSettings() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivityAndCollapse(intent)
    }
}

