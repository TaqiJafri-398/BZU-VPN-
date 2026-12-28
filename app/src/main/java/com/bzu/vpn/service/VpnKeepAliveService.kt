package com.bzu.vpn.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.bzu.vpn.vpn.Notifications
import com.bzu.vpn.vpn.VpnManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Keeps the process in the foreground while a tunnel is up and owns the ongoing
 * notification (status + disconnect action).
 *
 * The VPN itself is created by `com.wireguard.android.backend.GoBackend`, which
 * runs its own `VpnService`; this class only makes sure that service is never
 * killed for being in the background.
 */
class VpnKeepAliveService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        startForegroundCompat(VpnManager.state.value)
        scope.launch {
            VpnManager.state.collect { state ->
                notify(state)
                if (state.status == VpnManager.Status.DISCONNECTED) stopSelf()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> VpnManager.disconnect()
            ACTION_START -> startForegroundCompat(VpnManager.state.value)
            else -> Unit
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(state: VpnManager.VpnState) {
        val notification = Notifications.build(this, state)
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(
                    Notifications.ID_STATUS,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(Notifications.ID_STATUS, notification)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "startForeground failed", t)
        }
    }

    private fun notify(state: VpnManager.VpnState) {
        try {
            NotificationManagerCompat.from(this)
                .notify(Notifications.ID_STATUS, Notifications.build(this, state))
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to update notification", t)
        }
    }

    companion object {
        private const val TAG = "VpnKeepAlive"
        const val ACTION_START = "com.bzu.vpn.action.START"
        const val ACTION_STOP = "com.bzu.vpn.action.STOP"

        fun startOrIgnore(context: Context?) {
            if (context == null) return
            val intent = Intent(context, VpnKeepAliveService::class.java).setAction(ACTION_START)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (t: Throwable) {
                // Android 12+ forbids starting a foreground service from the
                // background. The tunnel itself still works while the app is visible.
                Log.w(TAG, "Foreground service not allowed right now", t)
            }
        }

        fun stop(context: Context?) {
            if (context == null) return
            try {
                context.stopService(Intent(context, VpnKeepAliveService::class.java))
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to stop keep-alive service", t)
            }
        }
    }
}
