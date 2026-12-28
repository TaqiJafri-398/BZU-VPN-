package com.bzu.vpn.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** App settings kept in sync with [AppPrefs] and exposed to Compose. */
object SettingsRepository {

    private var prefs: AppPrefs? = null

    private val _autoConnect = MutableStateFlow(true)
    val autoConnect: StateFlow<Boolean> = _autoConnect.asStateFlow()

    private val _splitTunnel = MutableStateFlow(false)
    val splitTunnel: StateFlow<Boolean> = _splitTunnel.asStateFlow()

    private val _excludedPackages = MutableStateFlow<Set<String>>(emptySet())
    val excludedPackages: StateFlow<Set<String>> = _excludedPackages.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val storage = AppPrefs(context)
        prefs = storage
        _autoConnect.value = storage.autoConnect
        _splitTunnel.value = storage.splitTunnel
        _excludedPackages.value = storage.excludedPackages
    }

    fun setAutoConnect(value: Boolean) {
        _autoConnect.value = value
        prefs?.autoConnect = value
    }

    fun setSplitTunnel(value: Boolean) {
        _splitTunnel.value = value
        prefs?.splitTunnel = value
    }

    fun setExcludedPackages(value: Set<String>) {
        _excludedPackages.value = value
        prefs?.excludedPackages = value
    }

    fun autoConnectNow(): Boolean = _autoConnect.value

    fun splitTunnelNow(): Boolean = _splitTunnel.value

    fun excludedNow(): Set<String> = _excludedPackages.value
}
