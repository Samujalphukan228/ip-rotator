package com.iprotator.app.vpn

import kotlinx.coroutines.flow.MutableStateFlow

enum class Mode { AUTO, LOCATION }

enum class VpnStatus { DISCONNECTED, CONNECTING, CONNECTED, SWITCHING, ERROR }

data class VpnUiState(
    val status: VpnStatus = VpnStatus.DISCONNECTED,
    val mode: Mode = Mode.AUTO,
    val intervalSeconds: Int = 20,
    val currentServerId: String? = null,
    val currentServerName: String? = null,
    val currentLocation: String? = null,
    val publicIp: String? = null,
    val checkingIp: Boolean = false,
    val secondsUntilSwitch: Int? = null,
    val error: String? = null,
) {
    val isActive: Boolean
        get() = status == VpnStatus.CONNECTED || status == VpnStatus.CONNECTING || status == VpnStatus.SWITCHING
}

/**
 * In-process state shared between RotatorService (the writer while running) and the UI.
 * The service and the activity always live in the same process.
 */
object VpnStateHolder {
    val state = MutableStateFlow(VpnUiState())
}
