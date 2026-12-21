package com.iprotator.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.iprotator.app.data.ConfigRepository
import com.iprotator.app.data.ServerConfig
import com.iprotator.app.data.Settings
import com.iprotator.app.vpn.Mode
import com.iprotator.app.vpn.RotatorService
import com.iprotator.app.vpn.VpnStateHolder
import com.iprotator.app.vpn.VpnUiState
import com.iprotator.app.vpn.fetchPublicIp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = ConfigRepository(application)
    private val settings = Settings(application)

    private val _servers = MutableStateFlow<List<ServerConfig>>(emptyList())
    val servers: StateFlow<List<ServerConfig>> = _servers

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    val state: StateFlow<VpnUiState> = VpnStateHolder.state

    init {
        refreshServers()
        VpnStateHolder.state.update {
            it.copy(mode = settings.mode, intervalSeconds = settings.intervalSeconds)
        }
    }

    fun refreshServers() {
        _servers.value = repo.loadAll()
    }

    fun dismissMessage() {
        _message.value = null
    }

    fun setMode(mode: Mode) {
        // Switching mode while connected: stop the active session, then remember the new mode.
        if (VpnStateHolder.state.value.isActive) {
            RotatorService.stop(getApplication<Application>())
        }
        settings.mode = mode
        VpnStateHolder.state.update { it.copy(mode = mode) }
    }

    fun setInterval(seconds: Int) {
        settings.intervalSeconds = seconds
        VpnStateHolder.state.update { it.copy(intervalSeconds = settings.intervalSeconds) }
    }

    fun connectAuto() {
        if (VpnStateHolder.state.value.isActive) return
        VpnStateHolder.state.update { it.copy(error = null, mode = Mode.AUTO) }
        RotatorService.startAuto(getApplication<Application>(), settings.intervalSeconds)
    }

    fun connectLocation(server: ServerConfig) {
        val current = VpnStateHolder.state.value
        if (current.isActive && current.currentServerId == server.id) return
        VpnStateHolder.state.update { it.copy(error = null) }
        RotatorService.startLocation(getApplication<Application>(), server.id)
    }

    fun disconnect() {
        RotatorService.stop(getApplication<Application>())
    }

    fun importConfigs(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { repo.import(uris) }
            refreshServers()
            val parts = mutableListOf<String>()
            if (result.imported > 0) {
                parts += "Imported ${result.imported} config${if (result.imported == 1) "" else "s"}"
            }
            if (result.errors.isNotEmpty()) {
                parts += "${result.errors.size} failed: ${result.errors.first()}"
            }
            _message.value = parts.joinToString(" · ").ifEmpty { "Nothing imported" }
        }
    }

    fun deleteServer(server: ServerConfig) {
        if (!server.imported) return
        val current = VpnStateHolder.state.value
        if (current.isActive && current.currentServerId == server.id) {
            RotatorService.stop(getApplication<Application>())
        }
        repo.delete(server)
        refreshServers()
        _message.value = "Removed ${server.name}"
    }

    /** Refreshes the "real" (non-VPN) public IP while disconnected. */
    fun refreshMyIpWhenIdle() {
        viewModelScope.launch {
            if (VpnStateHolder.state.value.isActive || VpnStateHolder.state.value.checkingIp) return@launch
            VpnStateHolder.state.update { it.copy(checkingIp = true) }
            delay(400)
            val ip = fetchPublicIp()
            VpnStateHolder.state.update {
                if (it.isActive) it else it.copy(publicIp = ip, checkingIp = false)
            }
        }
    }
}
