package com.bzu.vpn.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bzu.vpn.BuildConfig
import com.bzu.vpn.data.Developer
import com.bzu.vpn.data.RemoteConfigRepository
import com.bzu.vpn.data.ServerRepository
import com.bzu.vpn.data.SettingsRepository
import com.bzu.vpn.model.ServerProfile
import com.bzu.vpn.ui.components.GradientBackdrop
import com.bzu.vpn.ui.screens.HomeScreen
import com.bzu.vpn.ui.screens.ServersScreen
import com.bzu.vpn.ui.screens.SettingsScreen
import com.bzu.vpn.ui.theme.BzuColors
import com.bzu.vpn.vpn.VpnManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun BzuApp(onConnectRequested: () -> Unit) {
    val context = LocalContext.current
    val state by VpnManager.state.collectAsStateWithLifecycle()
    val servers by ServerRepository.servers.collectAsStateWithLifecycle()
    val selectedId by ServerRepository.selectedId.collectAsStateWithLifecycle()
    val autoConnect by SettingsRepository.autoConnect.collectAsStateWithLifecycle()
    val splitTunnel by SettingsRepository.splitTunnel.collectAsStateWithLifecycle()
    val excluded by SettingsRepository.excludedPackages.collectAsStateWithLifecycle()
    val logs by VpnManager.logs.collectAsStateWithLifecycle()
    val remote by RemoteConfigRepository.config.collectAsStateWithLifecycle()
    val updatesSyncing by RemoteConfigRepository.syncing.collectAsStateWithLifecycle()
    val updatesLastSyncAt by RemoteConfigRepository.lastSyncAt.collectAsStateWithLifecycle()

    var tab by remember { mutableStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }
    var showGenerator by remember { mutableStateOf(false) }
    var updateDismissed by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        RemoteConfigRepository.init(context)
        ServerRepository.pruneExpired()
        if (RemoteConfigRepository.shouldAutoSync()) {
            RemoteConfigRepository.sync()
            ServerRepository.pruneExpired()
        }
    }

    LaunchedEffect(message) {
        val current = message
        if (current != null) {
            snackbarHostState.showSnackbar(current)
            message = null
        }
    }

    val selected = servers.firstOrNull { it.id == selectedId } ?: servers.firstOrNull()
    val expired = selected?.isExpired() == true
    val hasUsableConfig = selected != null && !expired
    val updateRequired = remote.minVersionCode > BuildConfig.VERSION_CODE

    fun openLink(url: String) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure { message = "No app can open that link" }
    }

    fun startTunnel() {
        when {
            updateRequired -> {
                updateDismissed = false
                message = "Update BZU VPN to keep using it"
            }

            !hasUsableConfig && remote.requireConfig -> showGenerator = true

            else -> onConnectRequested()
        }
    }

    fun useCreatedServer(profile: ServerProfile) {
        showGenerator = false
        ServerRepository.pruneExpired()
        ServerRepository.add(listOf(profile))
        ServerRepository.select(profile.id)
        message = if (profile.hasTrial) "Config created — trial started" else "Config created"
        if (state.isUp) {
            VpnManager.disconnect()
            scope.launch {
                var waited = 0
                while (waited < 6_000 && VpnManager.state.value.status != VpnManager.Status.DISCONNECTED) {
                    delay(200)
                    waited += 200
                }
                onConnectRequested()
            }
        } else {
            onConnectRequested()
        }
    }

    GradientBackdrop {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                NavigationBar(
                    containerColor = BzuColors.Card.copy(alpha = 0.94f),
                    tonalElevation = 0.dp,
                ) {
                    NavigationBarItem(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        icon = { Icon(imageVector = Icons.Filled.Home, contentDescription = null) },
                        label = { Text("Home") },
                    )
                    NavigationBarItem(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        icon = { Icon(imageVector = Icons.Filled.Place, contentDescription = null) },
                        label = { Text("Servers") },
                    )
                    NavigationBarItem(
                        selected = tab == 2,
                        onClick = { tab = 2 },
                        icon = { Icon(imageVector = Icons.Filled.Settings, contentDescription = null) },
                        label = { Text("Settings") },
                    )
                }
            },
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                when (tab) {
                    0 -> HomeScreen(
                        state = state,
                        selected = selected,
                        serverCount = servers.size,
                        trialHours = remote.trialHours,
                        announcement = remote.announcement,
                        onToggle = {
                            if (state.isUp) VpnManager.disconnect() else startTunnel()
                        },
                        onOpenServers = { tab = 1 },
                        onAddServer = {
                            tab = 0
                            showAdd = true
                        },
                        onOpenSettings = { tab = 2 },
                        onDismissError = { VpnManager.dismissError() },
                        onContactDeveloper = { Developer.openWhatsApp(context) },
                        onCreateConfig = { showGenerator = true },
                    )

                    1 -> ServersScreen(
                        servers = servers,
                        selectedId = selected?.id,
                        refreshing = refreshing,
                        onSelect = { id ->
                            if (id != selected?.id) {
                                ServerRepository.select(id)
                                if (state.isUp) {
                                    VpnManager.disconnect()
                                    message = "Reconnecting with the new server…"
                                    scope.launch {
                                        var waited = 0
                                        while (waited < 6_000 &&
                                            VpnManager.state.value.status != VpnManager.Status.DISCONNECTED
                                        ) {
                                            delay(200)
                                            waited += 200
                                        }
                                        onConnectRequested()
                                    }
                                } else {
                                    message = "Server selected"
                                }
                            }
                        },
                        onDelete = { id -> ServerRepository.remove(id) },
                        onAdd = { showAdd = true },
                        onRefresh = {
                            refreshing = true
                            scope.launch {
                                val outcome = ServerRepository.refreshSubscriptions()
                                refreshing = false
                                message = outcome.message
                            }
                        },
                    )

                    else -> SettingsScreen(
                        autoConnect = autoConnect,
                        splitTunnel = splitTunnel,
                        excludedCount = excluded.size,
                        onAutoConnectChange = { SettingsRepository.setAutoConnect(it) },
                        onSplitTunnelChange = { SettingsRepository.setSplitTunnel(it) },
                        onOpenAppPicker = { showAppPicker = true },
                        onShowLogs = { showLogs = true },
                        onShowHelp = { showHelp = true },
                        trialHours = remote.trialHours,
                        freeServerCount = remote.freeServers.size,
                        updatesSyncing = updatesSyncing,
                        updatesLastSyncAt = updatesLastSyncAt,
                        onCheckUpdates = {
                            scope.launch {
                                val outcome = RemoteConfigRepository.sync(force = true)
                                ServerRepository.pruneExpired()
                                message = outcome
                            }
                        },
                        onContactDeveloper = { Developer.openWhatsApp(context) },
                    )
                }
            }
        }
    }

    if (showAdd) {
        AddServerDialog(
            onDismiss = { showAdd = false },
            onImported = { outcome ->
                val added = ServerRepository.add(outcome.profiles)
                showAdd = false
                val warning = outcome.warning
                message = when {
                    added == 0 -> "That configuration is already saved"
                    warning != null -> "Added $added server(s). $warning"
                    else -> "Added $added server(s)"
                }
            },
        )
    }

    if (showGenerator) {
        GenerateConfigDialog(
            trialHours = remote.trialHours,
            allowWarp = remote.allowWarp,
            freeServers = remote.freeServers,
            onDismiss = { showGenerator = false },
            onImportOwn = {
                showGenerator = false
                showAdd = true
            },
            onCreated = { profile -> useCreatedServer(profile) },
        )
    }

    if (showAppPicker) {
        AppPickerDialog(
            initial = excluded,
            onDismiss = { showAppPicker = false },
            onSave = { packages ->
                SettingsRepository.setExcludedPackages(packages)
                showAppPicker = false
                message = "${packages.size} app(s) excluded from the tunnel"
            },
        )
    }

    if (showLogs) {
        LogsDialog(logs = logs, onDismiss = { showLogs = false })
    }

    if (showHelp) {
        HelpDialog(onDismiss = { showHelp = false })
    }

    if (updateRequired && !updateDismissed) {
        AlertDialog(
            onDismissRequest = { updateDismissed = true },
            title = { Text(text = "Update required") },
            text = {
                Text(
                    text = "A new version of BZU VPN is available. This build is no longer supported — " +
                        "install the update to keep connecting.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    openLink(remote.updateUrl)
                    updateDismissed = true
                }) {
                    Text(text = "Update now", color = BzuColors.Cyan)
                }
            },
            dismissButton = {
                TextButton(onClick = { updateDismissed = true }) {
                    Text(text = "Later", color = BzuColors.TextMid)
                }
            },
            containerColor = BzuColors.Card,
            titleContentColor = BzuColors.TextHi,
            textContentColor = BzuColors.TextMid,
        )
    }
}
