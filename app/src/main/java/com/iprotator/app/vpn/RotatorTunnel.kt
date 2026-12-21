package com.iprotator.app.vpn

import android.util.Log
import com.wireguard.android.backend.Tunnel

/**
 * Minimal Tunnel implementation for the WireGuard GoBackend.
 * The name must match [a-zA-Z0-9_=+.-]{1,15} because it is used as the tunnel/interface name.
 */
class RotatorTunnel(private val tunnelName: String) : Tunnel {

    override fun getName(): String = tunnelName

    override fun onStateChange(newState: Tunnel.State) {
        Log.d(TAG, "$tunnelName -> $newState")
    }

    companion object {
        private const val TAG = "RotatorTunnel"
    }
}
