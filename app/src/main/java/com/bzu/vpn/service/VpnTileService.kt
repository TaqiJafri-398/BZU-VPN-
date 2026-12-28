package com.bzu.vpn.service

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import com.bzu.vpn.MainActivity
import com.bzu.vpn.R
import com.bzu.vpn.vpn.VpnManager

/** Quick Settings tile: shows the current state and disconnects when tapped while connected. */
class VpnTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        val current = VpnManager.state.value
        if (current.isUp) {
            VpnManager.disconnect()
            refresh()
        } else {
            openApp()
        }
    }

    private fun refresh() {
        val tile = qsTile ?: return
        tile.state = if (VpnManager.state.value.isConnected) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.app_name)
        try {
            tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_vpn)
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to set tile icon", t)
        }
        tile.updateTile()
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to open app from tile", t)
        }
    }

    private companion object {
        const val TAG = "VpnTileService"
    }
}
