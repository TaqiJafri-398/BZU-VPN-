package com.bzu.vpn.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bzu.vpn.vpn.VpnManager

/** Re-establishes the tunnel after a reboot / app update when auto-connect is enabled. */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null) return
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        // The Application class has already initialised the singletons.
        VpnManager.autoConnectIfEnabled()
    }
}
