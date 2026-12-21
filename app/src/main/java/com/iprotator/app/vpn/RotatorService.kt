package com.iprotator.app.vpn

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.iprotator.app.MainActivity
import com.iprotator.app.R
import com.iprotator.app.data.ConfigRepository
import com.iprotator.app.data.ServerConfig
import com.iprotator.app.data.Settings
import com.wireguard.android.backend.BackendException
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.ceil

/**
 * Foreground service that owns the WireGuard tunnel.
 *
 *  AUTO mode:     cycles through every config every N seconds (default 20s).
 *  LOCATION mode: connects to one chosen config and stays there.
 */
class RotatorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val vpnMutex = Mutex()
    private var rotationJob: Job? = null

    @Volatile
    private var currentTunnel: RotatorTunnel? = null

    @Volatile
    private var backend: GoBackend? = null

    // Monotonic session token: stale coroutines can never overwrite newer state or stop the service.
    private var sessionId = 0
    private lateinit var settings: Settings

    override fun onCreate() {
        super.onCreate()
        settings = Settings(applicationContext)
        ensureChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            if (rotationJob == null) stopSelf()
            return START_NOT_STICKY
        }
        when (intent.action) {
            ACTION_STOP -> stopEverything()
            ACTION_START -> {
                val mode = runCatching {
                    Mode.valueOf(intent.getStringExtra(EXTRA_MODE) ?: Mode.AUTO.name)
                }.getOrDefault(Mode.AUTO)
                val interval = intent.getIntExtra(EXTRA_INTERVAL, Settings.DEFAULT_INTERVAL)
                    .coerceIn(Settings.MIN_INTERVAL, Settings.MAX_INTERVAL)
                val serverId = intent.getStringExtra(EXTRA_SERVER_ID)
                startForegroundCompat(buildNotification("IP Rotator", "Preparing tunnel…"))
                startSession(mode, interval, serverId)
            }
            else -> if (rotationJob == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startSession(mode: Mode, intervalSeconds: Int, serverId: String?) {
        val session = ++sessionId
        rotationJob?.cancel()
        rotationJob = serviceScope.launch {
            try {
                when (mode) {
                    Mode.AUTO -> runAutoRotation(session, intervalSeconds)
                    Mode.LOCATION -> runLocation(session, serverId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Session failed", e)
                failSession(session, humanMessage(e))
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Mode 1: auto-rotate
    // ---------------------------------------------------------------------------------------------
    private suspend fun runAutoRotation(session: Int, intervalSeconds: Int) {
        val repo = ConfigRepository(applicationContext)
        var servers = repo.loadAll()
        if (servers.isEmpty()) {
            failSession(session, NO_SERVERS_MESSAGE)
            return
        }

        // Resume after the last used server when possible, otherwise start from the first.
        var index = servers.indexOfFirst { it.id == settings.lastServerId }
            .let { if (it >= 0) (it + 1) % servers.size else 0 }

        while (currentCoroutineContext().isActive) {
            if (session != sessionId) return

            // Reload each round so newly imported configs are picked up without reconnecting manually.
            servers = repo.loadAll()
            if (servers.isEmpty()) {
                failSession(session, NO_SERVERS_MESSAGE)
                return
            }
            val server = servers[index % servers.size]

            updateState(session) {
                it.copy(
                    status = VpnStatus.SWITCHING,
                    mode = Mode.AUTO,
                    intervalSeconds = intervalSeconds,
                    secondsUntilSwitch = null,
                    publicIp = null,
                    error = null,
                )
            }
            updateNotification("Switching…", "Connecting to ${server.name}")

            try {
                connect(server)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to connect to ${server.name}", e)
                if (e is BackendException && e.reason == BackendException.Reason.VPN_NOT_AUTHORIZED) {
                    failSession(session, "VPN permission was revoked. Tap connect and allow the VPN request again.")
                    return
                }
                // Skip the broken server and try the next one shortly.
                updateState(session) {
                    it.copy(
                        status = VpnStatus.SWITCHING,
                        currentServerId = null,
                        currentServerName = null,
                        currentLocation = null,
                        error = "Couldn't connect to ${server.name}: ${humanMessage(e)}",
                    )
                }
                index++
                delay(1500)
                continue
            }

            settings.lastServerId = server.id
            updateState(session) {
                it.copy(
                    status = VpnStatus.CONNECTED,
                    currentServerId = server.id,
                    currentServerName = server.name,
                    currentLocation = server.location,
                    secondsUntilSwitch = intervalSeconds,
                    error = null,
                )
            }
            updateNotification("Connected · ${server.name}", "Auto-rotating every ${intervalSeconds}s")

            val ip = fetchPublicIp()
            updateState(session) {
                if (it.currentServerId == server.id) it.copy(publicIp = ip ?: it.publicIp) else it
            }

            // Countdown until the next switch.
            val intervalMs = intervalSeconds * 1000L
            val endAt = SystemClock.elapsedRealtime() + intervalMs
            while (true) {
                if (session != sessionId) return
                val remaining = endAt - SystemClock.elapsedRealtime()
                if (remaining <= 0) break
                updateState(session) { it.copy(secondsUntilSwitch = ceil(remaining / 1000.0).toInt()) }
                delay(minOf(remaining, 200L))
            }
            index++
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Mode 2: connect to a specific server and stay there
    // ---------------------------------------------------------------------------------------------
    private suspend fun runLocation(session: Int, serverId: String?) {
        val repo = ConfigRepository(applicationContext)
        val servers = repo.loadAll()
        val server = servers.firstOrNull { it.id == serverId } ?: servers.firstOrNull()
        if (server == null) {
            failSession(session, NO_SERVERS_MESSAGE)
            return
        }

        updateState(session) {
            it.copy(
                status = VpnStatus.CONNECTING,
                mode = Mode.LOCATION,
                currentServerId = server.id,
                currentServerName = server.name,
                currentLocation = server.location,
                secondsUntilSwitch = null,
                publicIp = null,
                error = null,
            )
        }
        updateNotification("Connecting…", server.name)

        connect(server)
        settings.lastServerId = server.id

        val ip = fetchPublicIp()
        updateState(session) {
            it.copy(status = VpnStatus.CONNECTED, publicIp = ip)
        }
        updateNotification("Connected · ${server.name}", server.location)

        // Stay connected until the user disconnects or the system takes the VPN away.
        while (currentCoroutineContext().isActive) {
            delay(3000)
            if (session != sessionId) return
            val tunnel = currentTunnel
            val state = if (tunnel != null) runCatching { backend?.getState(tunnel) }.getOrNull() else null
            if (state != Tunnel.State.UP) {
                failSession(session, "The VPN was disconnected by the system.")
                return
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // WireGuard plumbing
    // ---------------------------------------------------------------------------------------------
    private suspend fun connect(server: ServerConfig) {
        vpnMutex.withLock {
            withContext(Dispatchers.IO) {
                val config = Config.parse(server.raw.byteInputStream())
                val b = backend ?: GoBackend(applicationContext).also { backend = it }
                val tunnel = RotatorTunnel(tunnelNameFor(server.id))
                // GoBackend tears down the previous tunnel automatically when a new one goes UP.
                b.setState(tunnel, Tunnel.State.UP, config)
                currentTunnel = tunnel
            }
        }
    }

    private suspend fun disconnectTunnel() {
        vpnMutex.withLock {
            withContext(Dispatchers.IO) {
                val tunnel = currentTunnel ?: return@withContext
                val b = backend ?: return@withContext
                runCatching { b.setState(tunnel, Tunnel.State.DOWN, null) }
                    .onFailure { Log.w(TAG, "Error tearing down tunnel", it) }
                currentTunnel = null
            }
        }
    }

    /** Tunnel/interface name: "wg" + hex hashCode, at most 10 chars, valid for IFNAMSIZ. */
    private fun tunnelNameFor(id: String): String = "wg" + Integer.toHexString(id.hashCode())

    // ---------------------------------------------------------------------------------------------
    // Stop / error handling
    // ---------------------------------------------------------------------------------------------
    private fun stopEverything() {
        val session = ++sessionId
        rotationJob?.cancel()
        rotationJob = null
        serviceScope.launch {
            runCatching { disconnectTunnel() }
            if (session != sessionId) return@launch // a new session started in the meantime
            VpnStateHolder.state.update {
                it.copy(
                    status = VpnStatus.DISCONNECTED,
                    currentServerId = null,
                    currentServerName = null,
                    currentLocation = null,
                    secondsUntilSwitch = null,
                    publicIp = null,
                    checkingIp = false,
                    error = null,
                )
            }
            stopForegroundCompat()
            stopSelf()
        }
    }

    private suspend fun failSession(session: Int, message: String) {
        if (session != sessionId) return
        runCatching { disconnectTunnel() }
        if (session != sessionId) return
        VpnStateHolder.state.update {
            it.copy(
                status = VpnStatus.ERROR,
                error = message,
                currentServerId = null,
                currentServerName = null,
                currentLocation = null,
                secondsUntilSwitch = null,
                publicIp = null,
                checkingIp = false,
            )
        }
        stopForegroundCompat()
        stopSelf()
    }

    private fun updateState(session: Int, transform: (VpnUiState) -> VpnUiState) {
        if (session == sessionId) VpnStateHolder.state.update(transform)
    }

    private fun humanMessage(e: Exception): String = when (e) {
        is BackendException -> when (e.reason) {
            BackendException.Reason.VPN_NOT_AUTHORIZED -> "VPN permission not granted"
            BackendException.Reason.DNS_RESOLUTION_FAILURE ->
                "Server address could not be resolved. Check the Endpoint in the config."
            BackendException.Reason.TUN_CREATION_ERROR,
            BackendException.Reason.UNABLE_TO_START_VPN -> "Android could not start the VPN service"
            BackendException.Reason.TUNNEL_MISSING_CONFIG -> "The config is missing"
            else -> e.reason.name.lowercase().replace('_', ' ')
        }
        else -> e.message ?: e.javaClass.simpleName
    }

    override fun onDestroy() {
        rotationJob?.cancel()
        serviceScope.cancel()
        // If the service is destroyed without going through stopEverything(), tear the tunnel down.
        val tunnel = currentTunnel
        val b = backend
        if (tunnel != null && b != null) {
            runBlocking(Dispatchers.IO) {
                runCatching { b.setState(tunnel, Tunnel.State.DOWN, null) }
            }
        }
        currentTunnel = null
        super.onDestroy()
    }

    // ---------------------------------------------------------------------------------------------
    // Notification + foreground service
    // ---------------------------------------------------------------------------------------------
    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "VPN status",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Current VPN server and rotation status"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun startForegroundCompat(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun buildNotification(title: String, text: String): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, RotatorService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_vpn)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, "Stop", stopIntent)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    @SuppressLint("MissingPermission")
    private fun updateNotification(title: String, text: String) {
        // If POST_NOTIFICATIONS was denied on Android 13+, this call is simply ignored by the system.
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(title, text))
    }

    companion object {
        private const val TAG = "RotatorService"
        private const val CHANNEL_ID = "vpn_status"
        private const val NOTIFICATION_ID = 1001
        private const val NO_SERVERS_MESSAGE =
            "No server configs found. Import .conf files or add them to app/src/main/assets/servers/ and rebuild."

        const val ACTION_START = "com.iprotator.app.action.START"
        const val ACTION_STOP = "com.iprotator.app.action.STOP"
        const val EXTRA_MODE = "mode"
        const val EXTRA_INTERVAL = "interval"
        const val EXTRA_SERVER_ID = "server_id"

        fun startAuto(context: Context, intervalSeconds: Int) {
            val intent = Intent(context, RotatorService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_MODE, Mode.AUTO.name)
                .putExtra(EXTRA_INTERVAL, intervalSeconds)
            context.startForegroundService(intent)
        }

        fun startLocation(context: Context, serverId: String) {
            val intent = Intent(context, RotatorService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_MODE, Mode.LOCATION.name)
                .putExtra(EXTRA_SERVER_ID, serverId)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, RotatorService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
