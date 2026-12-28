package com.bzu.vpn.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.bzu.vpn.MainActivity
import com.bzu.vpn.R
import com.bzu.vpn.service.VpnKeepAliveService

/** Notification channel + ongoing status notification shown while the tunnel is up. */
object Notifications {

    const val ID_STATUS = 1001
    const val CHANNEL_STATUS = "vpn_status"
    const val CHANNEL_ALERTS = "vpn_alerts"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val status = NotificationChannel(
            CHANNEL_STATUS,
            context.getString(R.string.channel_status),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.channel_status_desc)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val alerts = NotificationChannel(
            CHANNEL_ALERTS,
            context.getString(R.string.channel_alerts),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_alerts_desc)
        }

        manager.createNotificationChannel(status)
        manager.createNotificationChannel(alerts)
    }

    fun build(context: Context, state: VpnManager.VpnState): Notification {
        val title = context.getString(
            when (state.status) {
                VpnManager.Status.CONNECTED -> R.string.notif_connected
                VpnManager.Status.CONNECTING -> R.string.notif_connecting
                VpnManager.Status.DISCONNECTING -> R.string.notif_disconnecting
                VpnManager.Status.ERROR -> R.string.notif_error
                VpnManager.Status.DISCONNECTED -> R.string.notif_disconnected
            },
        )

        val body = when (state.status) {
            VpnManager.Status.CONNECTED -> {
                val name = state.profile?.name.orEmpty().ifBlank { "BZU VPN" }
                val endpoint = state.profile?.endpoint.orEmpty()
                if (endpoint.isBlank()) name else "$name · $endpoint"
            }
            VpnManager.Status.CONNECTING -> "Negotiating WireGuard handshake…"
            VpnManager.Status.ERROR -> state.error ?: "Tap to review the connection"
            else -> "Tap to open BZU VPN"
        }

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openIntent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val openPendingIntent = PendingIntent.getActivity(context, 0, openIntent, flags)

        val builder = NotificationCompat.Builder(context, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_stat_vpn)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openPendingIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(state.isUp)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (state.isUp) {
            val stopIntent = Intent(context, VpnKeepAliveService::class.java)
                .setAction(VpnKeepAliveService.ACTION_STOP)
            val stopPendingIntent = PendingIntent.getService(context, 1, stopIntent, flags)
            builder.addAction(0, context.getString(R.string.notif_disconnect), stopPendingIntent)
        }

        return builder.build()
    }
}
