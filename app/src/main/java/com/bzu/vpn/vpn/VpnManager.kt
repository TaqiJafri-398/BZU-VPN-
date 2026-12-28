package com.bzu.vpn.vpn

import android.content.Context
import android.net.VpnService
import android.util.Log
import com.bzu.vpn.data.ServerRepository
import com.bzu.vpn.data.SettingsRepository
import com.bzu.vpn.model.ServerProfile
import com.bzu.vpn.service.VpnKeepAliveService
import com.bzu.vpn.util.ConfigTools
import com.wireguard.android.backend.BackendException
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Owns the single WireGuard tunnel of the app.
 *
 * The heavy lifting is done by the official `com.wireguard.android:tunnel`
 * library (userspace wireguard-go + tun2socks), which creates the Android
 * `VpnService` itself. Everything in here just drives it and mirrors its state
 * into flows for the UI, the notification and the Quick Settings tile.
 */
object VpnManager {

    private const val TAG = "VpnManager"
    private const val TUNNEL_NAME = "bzu-vpn"
    private const val STATS_INTERVAL_MS = 1_000L
    private const val MAX_LOG_LINES = 250

    enum class Status { DISCONNECTED, CONNECTING, CONNECTED, DISCONNECTING, ERROR }

    data class VpnState(
        val status: Status = Status.DISCONNECTED,
        val profile: ServerProfile? = null,
        val error: String? = null,
        val connectedAt: Long = 0L,
        val rxTotal: Long = 0L,
        val txTotal: Long = 0L,
        val rxSpeed: Long = 0L,
        val txSpeed: Long = 0L,
    ) {
        val isConnected: Boolean get() = status == Status.CONNECTED
        val isBusy: Boolean get() = status == Status.CONNECTING || status == Status.DISCONNECTING
        val isUp: Boolean get() = status == Status.CONNECTED || status == Status.CONNECTING
    }

    private val _state = MutableStateFlow(VpnState())
    val state: StateFlow<VpnState> = _state.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var appContext: Context? = null
    private var backend: GoBackend? = null
    private var tunnel: WgTunnel? = null
    private var statsJob: Job? = null

    @Volatile
    private var connecting = false

    /** Set when the user asks to disconnect while a connection attempt is still running. */
    @Volatile
    private var disconnectRequested = false

    fun init(context: Context) {
        if (appContext != null) return
        val application = context.applicationContext
        appContext = application
        ServerRepository.init(application)
        SettingsRepository.init(application)
        _state.update { it.copy(profile = ServerRepository.selected()) }
        GoBackend.setAlwaysOnCallback(GoBackend.AlwaysOnCallback { onAlwaysOnTriggered() })
    }

    // ------------------------------------------------------------------ connect

    /**
     * Starts the tunnel. The caller is responsible for having obtained VPN
     * consent through [VpnService.prepare] beforehand (MainActivity does this).
     */
    fun connect() {
        val context = appContext ?: return
        val profile = ServerRepository.selected() ?: run {
            _state.update {
                it.copy(status = Status.ERROR, error = "No server yet. Add a WireGuard configuration first.")
            }
            return
        }

        if (_state.value.isUp || connecting) return

        val consent = try {
            VpnService.prepare(context)
        } catch (t: Throwable) {
            Log.w(TAG, "prepare() failed", t)
            null
        }
        if (consent != null) {
            _state.update {
                it.copy(
                    status = Status.DISCONNECTED,
                    profile = profile,
                    error = "VPN permission is required. Tap connect and allow the request.",
                )
            }
            return
        }

        startTunnel(profile)
    }

    fun disconnect() {
        if (_state.value.status == Status.DISCONNECTED) return
        disconnectRequested = true
        _state.update { it.copy(status = Status.DISCONNECTING) }
        val currentTunnel = tunnel
        val currentBackend = backend
        if (currentTunnel == null || currentBackend == null) {
            finishDisconnected()
            return
        }
        scope.launch {
            try {
                currentBackend.setState(currentTunnel, Tunnel.State.DOWN, null)
            } catch (t: Throwable) {
                log("Disconnect warning: ${t.message ?: t.javaClass.simpleName}")
            } finally {
                finishDisconnected()
            }
        }
    }

    fun toggle() {
        if (_state.value.isUp || _state.value.status == Status.CONNECTING) disconnect() else connect()
    }

    fun permissionDenied() {
        _state.update {
            it.copy(
                status = Status.DISCONNECTED,
                error = "VPN permission denied. Tap connect and allow it to use the tunnel.",
            )
        }
    }

    fun dismissError() {
        _state.update { it.copy(error = null, status = if (it.isConnected) Status.CONNECTED else Status.DISCONNECTED) }
    }

    /** Used by the boot receiver; silently does nothing without consent. */
    fun autoConnectIfEnabled() {
        val context = appContext ?: return
        if (!SettingsRepository.autoConnectNow()) return
        if (_state.value.isUp) return
        val profile = ServerRepository.selected() ?: return
        val consent = try {
            VpnService.prepare(context)
        } catch (t: Throwable) {
            null
        }
        if (consent != null) {
            log("Auto-connect skipped: VPN permission missing")
            return
        }
        startTunnel(profile)
    }

    private fun onAlwaysOnTriggered() {
        log("Always-on VPN triggered by the system")
        val profile = ServerRepository.selected() ?: return
        if (_state.value.isUp) return
        startTunnel(profile)
    }

    // ------------------------------------------------------------------ internals

    private fun startTunnel(profile: ServerProfile) {
        if (connecting) return
        connecting = true
        disconnectRequested = false
        _state.update { it.copy(status = Status.CONNECTING, profile = profile, error = null) }
        log("Connecting to ${profile.name}${if (profile.endpoint.isNotEmpty()) " (${profile.endpoint})" else ""}")
        VpnKeepAliveService.startOrIgnore(appContext)

        scope.launch {
            try {
                val config = buildConfig(profile)
                val activeBackend = ensureBackend()
                val newTunnel = WgTunnel(TUNNEL_NAME) { newState -> onTunnelState(newState) }
                val result = activeBackend.setState(newTunnel, Tunnel.State.UP, config)
                if (disconnectRequested) {
                    // The user hit "disconnect" while the handshake was in flight.
                    try {
                        activeBackend.setState(newTunnel, Tunnel.State.DOWN, null)
                    } catch (t: Throwable) {
                        Log.w(TAG, "Unable to cancel the connection attempt", t)
                    }
                    finishDisconnected()
                    return@launch
                }
                if (result == Tunnel.State.UP) {
                    tunnel = newTunnel
                    _state.update {
                        it.copy(
                            status = Status.CONNECTED,
                            connectedAt = System.currentTimeMillis(),
                            error = null,
                        )
                    }
                    log("Tunnel is up")
                    startStats()
                } else {
                    fail("The tunnel did not start. Check the configuration.")
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to start tunnel", t)
                fail(describe(t))
            } finally {
                connecting = false
            }
        }
    }

    private suspend fun buildConfig(profile: ServerProfile): Config = withContext(Dispatchers.IO) {
        var text = profile.config
        val excluded = SettingsRepository.excludedNow()
        if (SettingsRepository.splitTunnelNow() && excluded.isNotEmpty()) {
            text = ConfigTools.withExcludedApplications(text, excluded)
            log("Split tunnelling: ${excluded.size} app(s) excluded")
        }
        Config.parse(BufferedReader(StringReader(text)))
    }

    private suspend fun ensureBackend(): GoBackend = withContext(Dispatchers.IO) {
        backend ?: GoBackend(appContext ?: error("VpnManager was not initialised")).also {
            backend = it
            val version = try {
                it.version
            } catch (t: Throwable) {
                "unknown"
            }
            log("WireGuard backend ready ($version)")
        }
    }

    private fun onTunnelState(newState: Tunnel.State) {
        when (newState) {
            Tunnel.State.UP -> {
                if (_state.value.status == Status.CONNECTING) {
                    _state.update {
                        it.copy(status = Status.CONNECTED, connectedAt = System.currentTimeMillis(), error = null)
                    }
                    startStats()
                }
            }
            Tunnel.State.DOWN -> {
                if (_state.value.status != Status.DISCONNECTED) {
                    log("Tunnel went down")
                    finishDisconnected()
                }
            }
            else -> Unit
        }
    }

    private fun startStats() {
        statsJob?.cancel()
        statsJob = scope.launch {
            var previousRx = 0L
            var previousTx = 0L
            while (isActive) {
                delay(STATS_INTERVAL_MS)
                val activeBackend = backend ?: break
                val activeTunnel = tunnel ?: break
                val stats = try {
                    activeBackend.getStatistics(activeTunnel)
                } catch (t: Throwable) {
                    null
                } ?: continue
                val rx = stats.totalRx()
                val tx = stats.totalTx()
                val deltaRx = if (rx >= previousRx) rx - previousRx else 0L
                val deltaTx = if (tx >= previousTx) tx - previousTx else 0L
                previousRx = rx
                previousTx = tx
                _state.update {
                    it.copy(
                        rxTotal = rx,
                        txTotal = tx,
                        rxSpeed = deltaRx * 1000L / STATS_INTERVAL_MS,
                        txSpeed = deltaTx * 1000L / STATS_INTERVAL_MS,
                    )
                }
            }
        }
    }

    private fun finishDisconnected() {
        val wasActive = _state.value.status != Status.DISCONNECTED
        statsJob?.cancel()
        statsJob = null
        tunnel = null
        connecting = false
        _state.update {
            it.copy(
                status = Status.DISCONNECTED,
                error = null,
                connectedAt = 0L,
                rxSpeed = 0L,
                txSpeed = 0L,
                rxTotal = 0L,
                txTotal = 0L,
            )
        }
        if (wasActive) log("Disconnected")
        VpnKeepAliveService.stop(appContext)
    }

    private fun fail(message: String) {
        statsJob?.cancel()
        statsJob = null
        tunnel = null
        log("Error: $message")
        _state.update { it.copy(status = Status.ERROR, error = message, rxSpeed = 0L, txSpeed = 0L) }
        VpnKeepAliveService.stop(appContext)
    }

    private fun describe(t: Throwable): String = when (t) {
        is BackendException -> describeReason(t.reason)
        is SecurityException -> "Android refused the VPN connection (permission revoked)."
        else -> t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
    }

    private fun describeReason(reason: BackendException.Reason): String = when (reason) {
        BackendException.Reason.VPN_NOT_AUTHORIZED -> "VPN permission is required."
        BackendException.Reason.UNABLE_TO_START_VPN -> "Could not start the Android VPN service."
        BackendException.Reason.TUN_CREATION_ERROR ->
            "Could not create the tunnel. Another VPN app may be active."
        BackendException.Reason.DNS_RESOLUTION_FAILURE ->
            "The server address could not be resolved. Check your internet connection."
        BackendException.Reason.GO_ACTIVATION_ERROR_CODE ->
            "WireGuard rejected the configuration. Check the keys in your config."
        BackendException.Reason.TUNNEL_MISSING_CONFIG -> "The configuration is missing."
        else -> "WireGuard error (${reason.name})"
    }

    fun log(message: String) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        _logs.update { current -> (listOf("$stamp  $message") + current).take(MAX_LOG_LINES) }
    }
}
