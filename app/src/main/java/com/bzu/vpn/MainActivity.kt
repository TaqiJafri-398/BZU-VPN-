package com.bzu.vpn

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.bzu.vpn.ui.BzuApp
import com.bzu.vpn.ui.theme.BzuTheme
import com.bzu.vpn.vpn.VpnManager

class MainActivity : ComponentActivity() {

    private var afterConsent: (() -> Unit)? = null

    private val vpnConsentLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val action = afterConsent
            afterConsent = null
            if (result.resultCode == Activity.RESULT_OK) {
                action?.invoke()
            } else {
                VpnManager.permissionDenied()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        VpnManager.init(applicationContext)
        requestNotificationPermission()
        setContent {
            BzuTheme {
                BzuApp(onConnectRequested = ::requestConnection)
            }
        }
    }

    /** Asks Android for VPN consent when needed, then starts the tunnel. */
    private fun requestConnection() {
        val consent = try {
            VpnService.prepare(this)
        } catch (t: Throwable) {
            Log.w("MainActivity", "VpnService.prepare() failed", t)
            null
        }
        if (consent == null) {
            VpnManager.connect()
            return
        }
        afterConsent = { VpnManager.connect() }
        try {
            vpnConsentLauncher.launch(consent)
        } catch (t: Throwable) {
            Log.w("MainActivity", "Unable to show VPN consent dialog", t)
            afterConsent = null
            VpnManager.permissionDenied()
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }
    }
}
