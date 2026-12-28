package com.bzu.vpn.vpn

import com.wireguard.android.backend.Tunnel

/** Minimal [Tunnel] implementation required by the WireGuard backend. */
class WgTunnel(
    private val tunnelName: String,
    private val onState: (Tunnel.State) -> Unit,
) : Tunnel {

    override fun getName(): String = tunnelName

    override fun onStateChange(newState: Tunnel.State) {
        onState(newState)
    }
}
