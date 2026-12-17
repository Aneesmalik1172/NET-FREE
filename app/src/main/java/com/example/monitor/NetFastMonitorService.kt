package com.example.monitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.model.OptimizationSessionState
import com.example.network.NetworkTelemetryEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

object NetworkMonitorCoordinator {
    private val _state = MutableStateFlow<OptimizationSessionState>(OptimizationSessionState.Idle)
    val state: StateFlow<OptimizationSessionState> = _state.asStateFlow()

    internal fun updateState(newState: OptimizationSessionState) {
        _state.value = newState
    }

    fun startMonitoring(
        context: Context,
        probeHost: String,
        activeDnsLabel: String,
        showNotification: Boolean = true,
    ) {
        val intent = Intent(context, NetFastMonitorService::class.java).apply {
            action = NetFastMonitorService.ACTION_START
            putExtra(NetFastMonitorService.EXTRA_PROBE_HOST, probeHost)
            putExtra(NetFastMonitorService.EXTRA_DNS_LABEL, activeDnsLabel)
            putExtra(NetFastMonitorService.EXTRA_SHOW_NOTIFICATION, showNotification)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (_: Exception) {
            // Fallback if Android restricts background service start from non-foreground state
            _state.value = OptimizationSessionState.Unavailable(
                "Background monitoring could not start under system power restrictions."
            )
        }
    }

    fun stopMonitoring(context: Context) {
        val intent = Intent(context, NetFastMonitorService::class.java).apply {
            action = NetFastMonitorService.ACTION_STOP
        }
        try {
            context.startService(intent)
        } catch (_: Exception) {
            _state.value = OptimizationSessionState.Idle
        }
    }
}

/**
 * Play-compliant Foreground Service (dataSync) for ongoing background network optimization
 * and stability monitoring. Explicitly stops when requested by the user and handles network
 * transitions cleanly via ConnectivityManager.NetworkCallback.
 */
class NetFastMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val telemetryEngine = NetworkTelemetryEngine()
    private var monitorJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var activeHost: String = "1.1.1.1"
    private var activeDnsLabel: String = "Cloudflare (1.1.1.1)"

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopMonitoringSession()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                activeHost = intent.getStringExtra(EXTRA_PROBE_HOST)?.takeIf { it.isNotBlank() } ?: "1.1.1.1"
                activeDnsLabel = intent.getStringExtra(EXTRA_DNS_LABEL)?.takeIf { it.isNotBlank() } ?: "Cloudflare (1.1.1.1)"
                startForegroundWithType(buildNotification("Optimizing & starting network monitor..."))
                registerConnectivityObserver()
                beginMonitoringLoop()
            }
        }
        return START_NOT_STICKY
    }

    private fun registerConnectivityObserver() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        networkCallback?.let {
            try {
                cm.unregisterNetworkCallback(it)
            } catch (_: Exception) {
            }
        }
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                updateNotification("Network active • Checking stability...")
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                val cur = NetworkMonitorCoordinator.state.value
                if (cur is OptimizationSessionState.Monitoring) {
                    val refreshedInfo = telemetryEngine.inspectNetworkConnection(this@NetFastMonitorService)
                    NetworkMonitorCoordinator.updateState(cur.copy(networkInfo = refreshedInfo))
                }
            }

            override fun onLost(network: Network) {
                updateNotification("Connection lost • Waiting for network...")
            }
        }
        networkCallback = cb
        try {
            cm.registerDefaultNetworkCallback(cb)
        } catch (_: Exception) {
        }
    }

    private fun beginMonitoringLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            NetworkMonitorCoordinator.updateState(OptimizationSessionState.Optimizing("Checking network & DNS latency..."))

            val info = telemetryEngine.inspectNetworkConnection(this@NetFastMonitorService)
            if (!info.isOnline) {
                NetworkMonitorCoordinator.updateState(
                    OptimizationSessionState.Unavailable("No active internet connection.")
                )
                stopMonitoringSession()
                return@launch
            }

            val dnsBench = telemetryEngine.benchmarkDnsResolvers()
            val fastest = dnsBench.firstOrNull { it.latencyMs != null }
            val probeHost = fastest?.host ?: activeHost
            val dnsLabel = fastest?.preset?.label ?: activeDnsLabel

            val startedAt = System.currentTimeMillis()
            val (startRx, startTx) = telemetryEngine.readTrafficSnapshot()

            while (isActive) {
                val currentInfo = telemetryEngine.inspectNetworkConnection(this@NetFastMonitorService)
                val probe = telemetryEngine.measurePingJitterLoss(probeHost, 443, sampleCount = 4)
                val (curRx, curTx) = telemetryEngine.readTrafficSnapshot()

                NetworkMonitorCoordinator.updateState(
                    OptimizationSessionState.Monitoring(
                        startedAtMs = startedAt,
                        networkInfo = currentInfo,
                        activeDnsLabel = dnsLabel,
                        pingMs = probe.pingMs,
                        jitterMs = probe.jitterMs,
                        packetLossPercent = probe.packetLossPercent,
                        stabilityLabel = probe.stabilityLabel,
                        rxBytes = (curRx - startRx).coerceAtLeast(0L),
                        txBytes = (curTx - startTx).coerceAtLeast(0L),
                    )
                )

                val pingText = probe.pingMs?.let { String.format(Locale.US, "%.0f ms", it) } ?: "-- ms"
                updateNotification("${currentInfo.transportLabel} • Ping $pingText • ${probe.stabilityLabel}")

                delay(4000L)
            }
        }
    }

    private fun stopMonitoringSession() {
        monitorJob?.cancel()
        networkCallback?.let { cb ->
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            try {
                cm?.unregisterNetworkCallback(cb)
            } catch (_: Exception) {
            }
        }
        networkCallback = null
        NetworkMonitorCoordinator.updateState(OptimizationSessionState.Idle)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundWithType(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(statusText: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(statusText))
    }

    private fun buildNotification(statusText: String): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "NET FAST Network Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Displays real-time network optimization and connection stability metrics."
            }
            nm.createNotificationChannel(channel)
        }

        val launchIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, NetFastMonitorService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("NET FAST • Monitoring")
            .setContentText(statusText)
            .setContentIntent(launchIntent)
            .addAction(0, "Stop", stopIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        networkCallback?.let { cb ->
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            try {
                cm?.unregisterNetworkCallback(cb)
            } catch (_: Exception) {
            }
        }
        serviceScope.cancel()
        if (NetworkMonitorCoordinator.state.value !is OptimizationSessionState.Unavailable) {
            NetworkMonitorCoordinator.updateState(OptimizationSessionState.Idle)
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.monitor.START"
        const val ACTION_STOP = "com.example.monitor.STOP"
        const val EXTRA_PROBE_HOST = "probe_host"
        const val EXTRA_DNS_LABEL = "dns_label"
        const val EXTRA_SHOW_NOTIFICATION = "show_notification"
        private const val CHANNEL_ID = "netfast_monitor_channel"
        private const val NOTIFICATION_ID = 7801
    }
}
