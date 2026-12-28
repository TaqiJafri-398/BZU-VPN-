package com.bzu.vpn

import android.app.Application
import com.bzu.vpn.data.ServerRepository
import com.bzu.vpn.data.SettingsRepository
import com.bzu.vpn.data.SharedConfigRepository
import com.bzu.vpn.vpn.Notifications
import com.bzu.vpn.vpn.VpnManager

class BzuVpnApp : Application() {

    override fun onCreate() {
        super.onCreate()
        ServerRepository.init(this)
        SettingsRepository.init(this)
        SharedConfigRepository.init(this)
        VpnManager.init(this)
        Notifications.createChannels(this)
    }
}
