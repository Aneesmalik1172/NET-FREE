package com.example.network

import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.example.model.WireGuardProfile
import com.example.model.WireGuardTunnelState
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.StringReader

/**
 * Manages the optional in-app WireGuard tunnel inside Gaming Mode.
 * Uses the official embeddable WireGuard GoBackend lazily so non-VPN modes
 * and unit tests incur zero overhead.
 */
class WireGuardTunnelManager(
    private val appContext: Context,
) {
    private val _state = MutableStateFlow<WireGuardTunnelState>(WireGuardTunnelState.Disconnected)
    val state: StateFlow<WireGuardTunnelState> = _state.asStateFlow()

    @Volatile
    private var backend: GoBackend? = null

    private var activeTunnel: NetFastWgTunnel? = null
    private var connectedAtMs: Long = 0L

    private class NetFastWgTunnel(
        private val tunnelName: String,
        private val onStateChanged: (Tunnel.State) -> Unit,
    ) : Tunnel {
        override fun getName(): String = tunnelName
        override fun onStateChange(newState: Tunnel.State) {
            onStateChanged(newState)
        }
    }

    fun parseAndValidateConfig(
        profileName: String,
        rawConfig: String,
    ): Result<WireGuardProfile> {
        val cleaned = rawConfig.trim()
        if (cleaned.isBlank()) {
            return Result.failure(IllegalArgumentException("WireGuard configuration cannot be empty."))
        }
        return try {
            val config = Config.parse(BufferedReader(StringReader(cleaned)))
            val iface = config.`interface`
            val peer = config.peers.firstOrNull()
                ?: return Result.failure(IllegalArgumentException("Configuration must include at least one [Peer] block."))

            val addrSummary = iface.addresses.joinToString(", ") { it.toString() }.ifBlank { "Auto" }
            val dnsSummary = iface.dnsServers.joinToString(", ") { it.hostAddress ?: it.toString() }.ifBlank { "System DNS" }
            val endpointSummary = peer.endpoint.map { it.toString() }.orElse("Dynamic Endpoint")
            val allowedSummary = peer.allowedIps.joinToString(", ") { it.toString() }.ifBlank { "0.0.0.0/0" }

            val resolvedName = profileName
                .removeSuffix(".conf")
                .trim()
                .take(40)
                .ifBlank { "Gaming Profile" }

            Result.success(
                WireGuardProfile(
                    profileName = resolvedName,
                    rawConfig = cleaned,
                    interfaceAddress = addrSummary,
                    dnsSummary = dnsSummary,
                    endpointSummary = endpointSummary,
                    allowedIpsSummary = allowedSummary,
                    updatedAtMs = System.currentTimeMillis(),
                )
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalArgumentException(e.localizedMessage ?: "Invalid WireGuard .conf format.")
            )
        }
    }

    fun prepareVpnIntent(context: Context = appContext): Intent? {
        return try {
            GoBackend.VpnService.prepare(context)
        } catch (_: Throwable) {
            try {
                VpnService.prepare(context)
            } catch (_: Throwable) {
                null
            }
        }
    }

    suspend fun connect(profile: WireGuardProfile): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val config = Config.parse(BufferedReader(StringReader(profile.rawConfig)))
            _state.value = WireGuardTunnelState.Connecting(profile.profileName)

            val wgBackend = backend ?: synchronized(this) {
                backend ?: GoBackend(appContext).also { backend = it }
            }

            // Tear down previous tunnel instance cleanly if active
            activeTunnel?.let { old ->
                runCatching { wgBackend.setState(old, Tunnel.State.DOWN, null) }
            }

            val tunnel = NetFastWgTunnel("netfastwg") { newState ->
                if (newState == Tunnel.State.DOWN && _state.value is WireGuardTunnelState.Connected) {
                    _state.value = WireGuardTunnelState.Disconnected
                }
            }
            activeTunnel = tunnel

            wgBackend.setState(tunnel, Tunnel.State.UP, config)
            connectedAtMs = System.currentTimeMillis()
            val stats = runCatching { wgBackend.getStatistics(tunnel) }.getOrNull()
            _state.value = WireGuardTunnelState.Connected(
                profileName = profile.profileName,
                endpoint = profile.endpointSummary.ifBlank { "WireGuard Peer" },
                rxBytes = stats?.totalRx() ?: 0L,
                txBytes = stats?.totalTx() ?: 0L,
                startedAtMs = connectedAtMs,
            )
            Result.success(Unit)
        } catch (e: Throwable) {
            val msg = e.localizedMessage ?: "Unable to start WireGuard tunnel."
            _state.value = WireGuardTunnelState.Error(msg)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun disconnect(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val wgBackend = backend
            val tunnel = activeTunnel
            if (wgBackend != null && tunnel != null) {
                wgBackend.setState(tunnel, Tunnel.State.DOWN, null)
            }
            activeTunnel = null
            _state.value = WireGuardTunnelState.Disconnected
            Result.success(Unit)
        } catch (e: Throwable) {
            _state.value = WireGuardTunnelState.Disconnected
            Result.failure(e)
        }
    }

    suspend fun refreshTrafficStats() = withContext(Dispatchers.IO) {
        val current = _state.value as? WireGuardTunnelState.Connected ?: return@withContext
        val wgBackend = backend ?: return@withContext
        val tunnel = activeTunnel ?: return@withContext
        val stats = runCatching { wgBackend.getStatistics(tunnel) }.getOrNull() ?: return@withContext
        _state.value = current.copy(
            rxBytes = stats.totalRx(),
            txBytes = stats.totalTx(),
        )
    }
}
