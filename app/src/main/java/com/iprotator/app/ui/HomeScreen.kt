package com.iprotator.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iprotator.app.data.ServerConfig
import com.iprotator.app.data.flagFor
import com.iprotator.app.vpn.Mode
import com.iprotator.app.vpn.VpnStatus
import com.iprotator.app.vpn.VpnUiState

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onConnectAuto: () -> Unit,
    onConnectServer: (ServerConfig) -> Unit,
    onDisconnect: () -> Unit,
    onImport: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val servers by viewModel.servers.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        val current = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(current)
        viewModel.dismissMessage()
    }

    // Refresh the real (non-VPN) IP whenever the app is idle.
    LaunchedEffect(state.status) {
        if (state.status == VpnStatus.DISCONNECTED || state.status == VpnStatus.ERROR) {
            viewModel.refreshMyIpWhenIdle()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header()
            StatusCard(state = state)
            ModeSelector(mode = state.mode, onModeChange = viewModel::setMode)
            val error = state.error
            if (error != null) {
                ErrorBanner(message = error)
            }
            when (state.mode) {
                Mode.AUTO -> AutoSection(
                    state = state,
                    servers = servers,
                    onIntervalChange = viewModel::setInterval,
                    onStart = onConnectAuto,
                    onStop = onDisconnect,
                )
                Mode.LOCATION -> LocationSection(
                    state = state,
                    servers = servers,
                    onSelectServer = onConnectServer,
                    onStop = onDisconnect,
                    onDeleteServer = viewModel::deleteServer,
                )
            }
            ImportFooter(onImport = onImport)
        }
    }
}

@Composable
private fun Header() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Autorenew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = "IP Rotator",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "WireGuard VPN · auto-rotate or pick a location",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusCard(state: VpnUiState) {
    val statusColor = when (state.status) {
        VpnStatus.CONNECTED -> Color(0xFF3DDC97)
        VpnStatus.CONNECTING, VpnStatus.SWITCHING -> Color(0xFFF5B25A)
        VpnStatus.ERROR -> MaterialTheme.colorScheme.error
        VpnStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when (state.status) {
        VpnStatus.CONNECTED -> "Connected"
        VpnStatus.CONNECTING -> "Connecting…"
        VpnStatus.SWITCHING -> "Switching server…"
        VpnStatus.ERROR -> "Not connected"
        VpnStatus.DISCONNECTED -> "Disconnected"
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = statusColor,
                )
                Spacer(Modifier.weight(1f))
                if (state.mode == Mode.AUTO && state.isActive && state.secondsUntilSwitch != null) {
                    Text(
                        text = "next in ${state.secondsUntilSwitch}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            if (state.currentServerName != null) {
                Column {
                    Text(
                        text = "SERVER",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = "${flagFor(state.currentLocation.orEmpty())}  ${state.currentServerName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val location = state.currentLocation
                    if (!location.isNullOrBlank() && location != "Unknown") {
                        Text(
                            text = location,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Text(
                    text = if (state.mode == Mode.AUTO) {
                        "Rotates through every server in your list."
                    } else {
                        "Pick a server below to connect."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "PUBLIC IP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = when {
                            state.checkingIp -> "Checking…"
                            state.publicIp != null -> state.publicIp
                            state.isActive -> "Checking…"
                            else -> "—"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                if (state.mode == Mode.AUTO && state.status == VpnStatus.CONNECTED && state.secondsUntilSwitch != null) {
                    val progress = (state.secondsUntilSwitch.toFloat() / state.intervalSeconds.coerceAtLeast(1))
                        .coerceIn(0f, 1f)
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.size(48.dp),
                            strokeWidth = 4.dp,
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                        Text(
                            text = "${state.secondsUntilSwitch}s",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSelector(mode: Mode, onModeChange: (Mode) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ModeTab(
            title = "Auto-rotate",
            icon = Icons.Rounded.Autorenew,
            selected = mode == Mode.AUTO,
            modifier = Modifier.weight(1f),
            onClick = { onModeChange(Mode.AUTO) },
        )
        ModeTab(
            title = "Location",
            icon = Icons.Rounded.Public,
            selected = mode == Mode.LOCATION,
            modifier = Modifier.weight(1f),
            onClick = { onModeChange(Mode.LOCATION) },
        )
    }
}

@Composable
private fun ModeTab(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val background = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val foreground = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = foreground,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            color = foreground,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun AutoSection(
    state: VpnUiState,
    servers: List<ServerConfig>,
    onIntervalChange: (Int) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionTitle("Rotation interval")
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            listOf(10, 20, 30, 60).forEach { seconds ->
                FilterChip(
                    selected = state.intervalSeconds == seconds,
                    onClick = { onIntervalChange(seconds) },
                    label = { Text("${seconds}s") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                )
            }
        }
        Text(
            text = if (state.isActive) {
                "Interval changes apply the next time you start rotating."
            } else {
                "The IP changes every ${state.intervalSeconds} seconds."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (state.isActive) {
            Button(
                onClick = onStop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Stop rotating", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
        } else {
            Button(
                onClick = onStart,
                enabled = servers.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Rounded.Autorenew, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Start rotating", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
        }

        SectionTitle("Servers in rotation (${servers.size})")
        if (servers.isEmpty()) {
            EmptyServersHint()
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                servers.forEachIndexed { index, server ->
                    val isCurrent = state.currentServerId == server.id && state.isActive
                    ServerRow(
                        server = server,
                        leading = index + 1,
                        active = isCurrent,
                        activeLabel = when {
                            isCurrent && state.status == VpnStatus.CONNECTED -> "Connected"
                            isCurrent && state.isActive -> "Switching…"
                            else -> null
                        },
                        onClick = null,
                        onDelete = null,
                    )
                }
            }
        }
    }
}

@Composable
private fun LocationSection(
    state: VpnUiState,
    servers: List<ServerConfig>,
    onSelectServer: (ServerConfig) -> Unit,
    onStop: () -> Unit,
    onDeleteServer: (ServerConfig) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle("Choose a location (${servers.size})")
        if (servers.isEmpty()) {
            EmptyServersHint()
        } else {
            servers.forEach { server ->
                val isCurrent = state.currentServerId == server.id && state.isActive
                ServerRow(
                    server = server,
                    active = isCurrent,
                    activeLabel = when {
                        isCurrent && state.status == VpnStatus.CONNECTED -> "Connected"
                        isCurrent && state.status == VpnStatus.CONNECTING -> "Connecting…"
                        isCurrent && state.status == VpnStatus.SWITCHING -> "Switching…"
                        else -> null
                    },
                    onClick = { onSelectServer(server) },
                    onDelete = if (server.imported && !isCurrent) ({ onDeleteServer(server) }) else null,
                )
            }
        }
        if (state.isActive && state.mode == Mode.LOCATION) {
            Button(
                onClick = onStop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Disconnect", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ServerRow(
    server: ServerConfig,
    leading: Int? = null,
    active: Boolean,
    activeLabel: String?,
    onClick: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(16.dp)
    val borderColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val background = if (active) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val base = Modifier
        .fillMaxWidth()
        .clip(shape)
        .background(background)
        .border(1.dp, borderColor, shape)
    val rowModifier = if (onClick != null) base.clickable(onClick = onClick) else base

    Row(
        modifier = rowModifier.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (leading != null) {
                Text(
                    text = "$leading",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Text(text = flagFor(server.location), style = MaterialTheme.typography.titleMedium)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (leading != null) "${flagFor(server.location)}  ${server.name}" else server.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = server.location,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (server.imported) {
                    Text(
                        text = "· imported",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (activeLabel != null) {
                Text(
                    text = activeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        if (active && activeLabel != null) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Active",
                tint = MaterialTheme.colorScheme.secondary,
            )
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete ${server.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyServersHint() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "No servers yet",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Import WireGuard .conf files with the button below, or put them in " +
                    "app/src/main/assets/servers/ and rebuild. See README.md for the free server setup script.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@Composable
private fun ImportFooter(onImport: () -> Unit) {
    Column(
        modifier = Modifier.padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = onImport,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Import .conf files")
        }
        Text(
            text = "Configs are stored only on this device. Each file can be a different server or location; " +
                "add # Name: and # Location: comment lines to label it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 1.2.sp,
    )
}
