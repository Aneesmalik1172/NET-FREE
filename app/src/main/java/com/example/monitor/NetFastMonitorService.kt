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
        skipInitialOptimizing: Boolean = false,
    ): Boolean {
        val intent = Intent(context, NetFastMonitorService::class.java).apply {
            action = NetFastMonitorService.ACTION_START
            putExtra(NetFastMonitorService.EXTRA_PROBE_HOST, probeHost)
            putExtra(NetFastMonitorService.EXTRA_DNS_LABEL, activeDnsLabel)
            putExtra(NetFastMonitorService.EXTRA_SHOW_NOTIFICATION, showNotification)
            putExtra(NetFastMonitorService.EXTRA_SKIP_INITIAL_OPTIMIZING, skipInitialOptimizing)
        }
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            true
        } catch (_: Throwable) {
            // Do not break active in-app CONNECTED session if OEM/Android blocks foreground service start
            false
        }
    }

    fun stopMonitoring(context: Context) {
        _state.value = OptimizationSessionState.Idle
        val intent = Intent(context, NetFastMonitorService::class.java).apply {
            action = NetFastMonitorService.ACTION_STOP
        }
        try {
            context.startService(intent)
        } catch (_: Throwable) {
            // Already reset synchronously to Idle above
        }
    }
}

/**
 * Play-compliant Foreground Service (dataSync) for ongoing background network optimization
 * and stability monitoring. Attaches seamlessly without resetting active CONNECTED state.
 */
class NetFastMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val telemetryEngine = NetworkTelemetryEngine()
    private var monitorJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var activeHost: String = "1.1.1.1"
    private var activeDnsLabel: String = "Cloudflare (1.1.1.1)"
    private var stoppedByUser: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stoppedByUser = true
                stopMonitoringSession()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                stoppedByUser = false
                activeHost = intent.getStringExtra(EXTRA_PROBE_HOST)?.takeIf { it.isNotBlank() } ?: "1.1.1.1"
                activeDnsLabel = intent.getStringExtra(EXTRA_DNS_LABEL)?.takeIf { it.isNotBlank() } ?: "Cloudflare (1.1.1.1)"
                val skipInitial = intent.getBooleanExtra(EXTRA_SKIP_INITIAL_OPTIMIZING, false)
                val fgStarted = try {
                    startForegroundWithType(
                        buildNotification(
                            if (skipInitial) "Connected • $activeDnsLabel" else "Optimizing & starting network monitor..."
                        )
                    )
                    true
                } catch (_: Throwable) {
                    false
                }
                if (!fgStarted) {
                    // Gracefully let ViewModel's in-app monitoring continue without crashing or disconnecting
                    stopSelf()
                    return START_NOT_STICKY
                }
                registerConnectivityObserver()
                beginMonitoringLoop(skipInitialOptimizing = skipInitial)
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
                updateNotification("Connected • Checking stability...")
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

    private fun beginMonitoringLoop(skipInitialOptimizing: Boolean) {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            if (!skipInitialOptimizing) {
                NetworkMonitorCoordinator.updateState(OptimizationSessionState.Optimizing("Checking network & DNS latency..."))
            }

            val info = telemetryEngine.inspectNetworkConnection(this@NetFastMonitorService)
            if (!info.isOnline) {
                if (!skipInitialOptimizing) {
                    NetworkMonitorCoordinator.updateState(
                        OptimizationSessionState.Unavailable("No active internet connection.")
                    )
                }
                stopSelf()
                return@launch
            }

            val probeHost: String
            val dnsLabel: String
            if (skipInitialOptimizing) {
                probeHost = activeHost
                dnsLabel = activeDnsLabel
            } else {
                val dnsBench = telemetryEngine.benchmarkDnsResolvers()
                val fastest = dnsBench.firstOrNull { it.latencyMs != null }
                probeHost = fastest?.host ?: activeHost
                dnsLabel = fastest?.preset?.label ?: activeDnsLabel
            }

            val currentMonitoring = NetworkMonitorCoordinator.state.value as? OptimizationSessionState.Monitoring
            val startedAt = currentMonitoring?.startedAtMs ?: System.currentTimeMillis()
            val (startRx, startTx) = telemetryEngine.readTrafficSnapshot()

            if (skipInitialOptimizing) {
                delay(2500L)
            }

            while (isActive) {
                val currentInfo = telemetryEngine.inspectNetworkConnection(this@NetFastMonitorService)
                val probe = telemetryEngine.measurePingJitterLoss(probeHost, 443, sampleCount = 3, connectTimeoutMs = 700)
                val (curRx, curTx) = telemetryEngine.readTrafficSnapshot()

                NetworkMonitorCoordinator.updateState(
                    OptimizationSessionState.Monitoring(
                        startedAtMs = startedAt,
                        networkInfo = currentInfo,
                        activeDnsLabel = dnsLabel,
                        pingMs = probe.pingMs ?: currentMonitoring?.pingMs,
                        jitterMs = probe.jitterMs ?: currentMonitoring?.jitterMs,
                        packetLossPercent = if (probe.pingMs != null) probe.packetLossPercent else (currentMonitoring?.packetLossPercent ?: 0.0),
                        stabilityLabel = if (probe.pingMs != null) probe.stabilityLabel else (currentMonitoring?.stabilityLabel ?: "Stable"),
                        rxBytes = (curRx - startRx).coerceAtLeast(0L),
                        txBytes = (curTx - startTx).coerceAtLeast(0L),
                    )
                )

                val pingText = probe.pingMs?.let { String.format(Locale.US, "%.0f ms", it) } ?: "live"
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
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Throwable) {
        }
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
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, buildNotification(statusText))
        } catch (_: Throwable) {
        }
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
            .setContentTitle("NET FAST • Connected")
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
        if (stoppedByUser && NetworkMonitorCoordinator.state.value !is OptimizationSessionState.Unavailable) {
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
        const val EXTRA_SKIP_INITIAL_OPTIMIZING = "skip_initial_optimizing"
        private const val CHANNEL_ID = "netfast_monitor_channel"
        private const val NOTIFICATION_ID = 7801
    }
}
