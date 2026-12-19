package com.example.viewmodel

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.VoiceAssistantManager
import com.example.data.BackendApiClient
import com.example.data.NetFastRepository
import com.example.model.AppSettingsModel
import com.example.model.BonusTaskItem
import com.example.model.DnsPreset
import com.example.model.GameRouteItem
import com.example.model.NetworkTelemetry
import com.example.model.OptimizationSessionState
import com.example.model.SubscriptionHistoryItem
import com.example.model.SubscriptionPlan
import com.example.model.SupportedGame
import com.example.model.UserProfile
import com.example.model.WireGuardProfile
import com.example.model.WireGuardTunnelState
import com.example.monitor.NetworkMonitorCoordinator
import com.example.network.NetworkTelemetryEngine
import com.example.network.WireGuardTunnelManager
import com.example.security.IdentityManager
import com.example.security.LocalVaultStore
import com.example.security.UserAppPreferences
import com.example.security.UserPreferencesStore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class NetFastMainViewModel(
    private val appContext: Context,
    private val identityManager: IdentityManager,
    private val preferencesStore: UserPreferencesStore,
    private val telemetryEngine: NetworkTelemetryEngine,
    private val repository: NetFastRepository?,
    private val backendApiClient: BackendApiClient?,
    private val localVaultStore: LocalVaultStore = LocalVaultStore(appContext),
    private val voiceAssistant: VoiceAssistantManager? = VoiceAssistantManager(appContext),
    private val wireGuardManager: WireGuardTunnelManager = WireGuardTunnelManager(appContext),
) : ViewModel() {

    val guestUserId: String = identityManager.getOrCreateGuestUserId()

    val preferences: StateFlow<UserAppPreferences> = preferencesStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserAppPreferences())

    private val _userProfile = MutableStateFlow(localVaultStore.loadUserProfile(guestUserId))
    val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    private val _appSettings = MutableStateFlow(
        localVaultStore.loadUpdatePopupCache()?.let { cached ->
            AppSettingsModel(
                updatePopupEnabled = cached.enabled,
                updatePopupMessage = cached.message,
                updatePopupUrl = cached.url,
                updatePopupUpdatedAtMs = cached.updatedAtMs,
            )
        } ?: AppSettingsModel()
    )
    val appSettings: StateFlow<AppSettingsModel> = _appSettings.asStateFlow()

    private val _subscriptionHistory = MutableStateFlow<List<SubscriptionHistoryItem>>(localVaultStore.loadHistory())
    val subscriptionHistory: StateFlow<List<SubscriptionHistoryItem>> = _subscriptionHistory.asStateFlow()

    private val _bonusTasks = MutableStateFlow<List<BonusTaskItem>>(localVaultStore.loadBonusTasks())
    val bonusTasks: StateFlow<List<BonusTaskItem>> = _bonusTasks.asStateFlow()

    private val _visitedBonusTaskIds = MutableStateFlow<Set<String>>(localVaultStore.loadVisitedBonusIds())
    val visitedBonusTaskIds: StateFlow<Set<String>> = _visitedBonusTaskIds.asStateFlow()

    private val _claimedBonusTaskIds = MutableStateFlow<Set<String>>(localVaultStore.loadClaimedBonusIds())
    val claimedBonusTaskIds: StateFlow<Set<String>> = _claimedBonusTaskIds.asStateFlow()

    private val _welcomeGiftClaimed = MutableStateFlow(localVaultStore.hasClaimedWelcomeGift())
    val welcomeGiftClaimed: StateFlow<Boolean> = _welcomeGiftClaimed.asStateFlow()

    val hasUnclaimedBonusGift: StateFlow<Boolean> = kotlinx.coroutines.flow.combine(
        _welcomeGiftClaimed,
        _bonusTasks,
        _claimedBonusTaskIds,
    ) { giftClaimed, tasks, claimedIds ->
        !giftClaimed || tasks.any { it.active && it.id !in claimedIds }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), !localVaultStore.hasClaimedWelcomeGift())

    private val _showPremiumExpiredDialog = MutableStateFlow(false)
    val showPremiumExpiredDialog: StateFlow<Boolean> = _showPremiumExpiredDialog.asStateFlow()

    private val _adminGames = MutableStateFlow<List<GameRouteItem>>(localVaultStore.loadAdminGames())
    val adminGames: StateFlow<List<GameRouteItem>> = _adminGames.asStateFlow()

    private val _userCustomGames = MutableStateFlow<List<GameRouteItem>>(localVaultStore.loadCustomGames())
    val userCustomGames: StateFlow<List<GameRouteItem>> = _userCustomGames.asStateFlow()

    val allGames: StateFlow<List<GameRouteItem>> = kotlinx.coroutines.flow.combine(
        _adminGames,
        _userCustomGames,
    ) { adminList, customList ->
        (GameRouteItem.builtInGames + adminList + customList).distinctBy { it.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), GameRouteItem.builtInGames)

    val activeGame: StateFlow<GameRouteItem> = kotlinx.coroutines.flow.combine(
        allGames,
        preferences,
    ) { games, prefs ->
        games.firstOrNull { it.id == prefs.selectedGameId }
            ?: games.firstOrNull { it.id == prefs.selectedGame.id }
            ?: GameRouteItem.fromSupportedGame(prefs.selectedGame)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        GameRouteItem.fromSupportedGame(SupportedGame.PUBG_MOBILE),
    )

    private val _wireGuardProfile = MutableStateFlow<WireGuardProfile?>(localVaultStore.loadWireGuardProfile())
    val wireGuardProfile: StateFlow<WireGuardProfile?> = _wireGuardProfile.asStateFlow()

    val wireGuardState: StateFlow<WireGuardTunnelState> = wireGuardManager.state

    val optimizationState: StateFlow<OptimizationSessionState> = NetworkMonitorCoordinator.state

    private val _telemetry = MutableStateFlow(
        NetworkTelemetry(networkInfo = telemetryEngine.inspectNetworkConnection(appContext))
    )
    val telemetry: StateFlow<NetworkTelemetry> = _telemetry.asStateFlow()

    private val _keyRedemptionBusy = MutableStateFlow(false)
    val keyRedemptionBusy: StateFlow<Boolean> = _keyRedemptionBusy.asStateFlow()

    private val _uiBannerMessage = MutableStateFlow<String?>(null)
    val uiBannerMessage: StateFlow<String?> = _uiBannerMessage.asStateFlow()

    private var activeBoostJob: Job? = null
    private var inAppMonitorJob: Job? = null
    private var wireGuardStatsJob: Job? = null

    init {
        startLiveTrafficAndConnectivityMonitor()
        syncBackgroundMonitoringTelemetry()
        repository?.let { initializeCloudStreams(it) }
    }

    private fun initializeCloudStreams(repo: NetFastRepository) {
        viewModelScope.launch {
            repo.ensureUserProfile(guestUserId)
            if (backendApiClient?.isConfigured() == true) {
                backendApiClient.registerGuestUser(guestUserId)
                backendApiClient.checkSubscriptionExpiry(guestUserId)
            }
        }

        viewModelScope.launch {
            repo.observeUserProfile(guestUserId)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { profile ->
                    if (profile != null) {
                        val local = localVaultStore.loadUserProfile(guestUserId)
                        val remoteExpiry = profile.subscriptionExpiry?.toDate()?.time ?: 0L
                        val localExpiry = local.subscriptionExpiry?.toDate()?.time ?: 0L
                        if (remoteExpiry > localExpiry || (!local.isCurrentlyPremium && profile.isCurrentlyPremium)) {
                            _userProfile.value = profile
                        } else {
                            _userProfile.value = local
                        }
                    }
                }
        }

        viewModelScope.launch {
            repo.observeAppSettingsWithMeta()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { snapshot ->
                    val remote = snapshot.value
                    val cached = localVaultStore.loadUpdatePopupCache()
                    val pendingPopup = localVaultStore.isUpdatePopupSyncPending()
                    val merged = when {
                        pendingPopup && cached != null -> remote.copy(
                            updatePopupEnabled = cached.enabled,
                            updatePopupMessage = cached.message,
                            updatePopupUrl = cached.url,
                            updatePopupUpdatedAtMs = cached.updatedAtMs,
                        )
                        snapshot.isFromCache && cached != null && cached.updatedAtMs > remote.updatePopupUpdatedAtMs -> remote.copy(
                            updatePopupEnabled = cached.enabled,
                            updatePopupMessage = cached.message,
                            updatePopupUrl = cached.url,
                            updatePopupUpdatedAtMs = cached.updatedAtMs,
                        )
                        else -> {
                            if (!snapshot.isFromCache) {
                                localVaultStore.saveUpdatePopupCache(
                                    enabled = remote.updatePopupEnabled,
                                    message = remote.updatePopupMessage,
                                    url = remote.updatePopupUrl,
                                    updatedAtMs = remote.updatePopupUpdatedAtMs,
                                )
                            }
                            remote
                        }
                    }
                    _appSettings.value = merged
                    if (merged.cloudFunctionsBaseUrl.isNotBlank()) {
                        backendApiClient?.dynamicBaseUrl = merged.cloudFunctionsBaseUrl
                    }
                }
        }

        viewModelScope.launch {
            repo.observeBonusTasksWithMeta()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    android.util.Log.e("NetFastSync", "Bonus sync error: ${(fsErr ?: error).message}")
                }
                .collect { snapshot ->
                    val localTasks = localVaultStore.loadBonusTasks()
                    val pendingIds = localVaultStore.loadUnsyncedBonusIds()
                    val merged = if (snapshot.isFromCache) {
                        (snapshot.items + localTasks)
                            .distinctBy { it.id.ifBlank { "${it.platform}_${it.url}_${it.rewardKey}" } }
                            .filter { it.active }
                    } else {
                        val pendingLocal = localTasks.filter { it.id in pendingIds && it.active }
                        (snapshot.items + pendingLocal)
                            .distinctBy { it.id.ifBlank { "${it.platform}_${it.url}_${it.rewardKey}" } }
                            .filter { it.active }
                    }
                    localVaultStore.saveBonusTasks(merged)
                    _bonusTasks.value = merged
                }
        }

        viewModelScope.launch {
            repo.observeAdminGames()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { remoteGames ->
                    val localAdmin = localVaultStore.loadAdminGames()
                    val merged = (remoteGames + localAdmin)
                        .distinctBy { it.id.ifBlank { "${it.title}_${it.probeHost}_${it.probePort}" } }
                    localVaultStore.saveAdminGames(merged)
                    _adminGames.value = merged
                }
        }

        viewModelScope.launch {
            repo.observeSubscriptionHistory(guestUserId)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { items ->
                    if (items.isNotEmpty()) {
                        _subscriptionHistory.value = (items + localVaultStore.loadHistory()).distinctBy { it.id }
                    }
                }
        }
    }

    fun refreshLocalState() {
        _userProfile.value = localVaultStore.loadUserProfile(guestUserId)
        _subscriptionHistory.value = localVaultStore.loadHistory()
        _welcomeGiftClaimed.value = localVaultStore.hasClaimedWelcomeGift()
        _claimedBonusTaskIds.value = localVaultStore.loadClaimedBonusIds()
        val localTasks = localVaultStore.loadBonusTasks()
        val merged = (_bonusTasks.value + localTasks)
            .distinctBy { it.id.ifBlank { "${it.platform}_${it.url}_${it.rewardKey}" } }
            .filter { it.active }
        _bonusTasks.value = merged

        val localAdminGames = localVaultStore.loadAdminGames()
        _adminGames.value = (_adminGames.value + localAdminGames)
            .distinctBy { it.id.ifBlank { "${it.title}_${it.probeHost}_${it.probePort}" } }
        _userCustomGames.value = localVaultStore.loadCustomGames()
        _wireGuardProfile.value = localVaultStore.loadWireGuardProfile()
        localVaultStore.loadUpdatePopupCache()?.let { cached ->
            val cur = _appSettings.value
            if (cached.updatedAtMs >= cur.updatePopupUpdatedAtMs) {
                _appSettings.value = cur.copy(
                    updatePopupEnabled = cached.enabled,
                    updatePopupMessage = cached.message,
                    updatePopupUrl = cached.url,
                    updatePopupUpdatedAtMs = cached.updatedAtMs,
                )
            }
        }
    }

    private fun startLiveTrafficAndConnectivityMonitor() {
        viewModelScope.launch {
            var (prevRx, prevTx) = telemetryEngine.readTrafficSnapshot()
            while (isActive) {
                delay(2000L)
                val netInfo = telemetryEngine.inspectNetworkConnection(appContext)
                if (!_telemetry.value.isSpeedTesting && !_telemetry.value.isOptimizing) {
                    val (curRx, curTx) = telemetryEngine.readTrafficSnapshot()
                    val dlMbps = ((curRx - prevRx).coerceAtLeast(0L) * 8.0) / 2_000_000.0
                    val ulMbps = ((curTx - prevTx).coerceAtLeast(0L) * 8.0) / 2_000_000.0
                    prevRx = curRx
                    prevTx = curTx
                    _telemetry.update {
                        it.copy(
                            downloadMbps = dlMbps,
                            uploadMbps = ulMbps,
                            networkInfo = netInfo,
                        )
                    }
                } else {
                    _telemetry.update { it.copy(networkInfo = netInfo) }
                }
            }
        }
    }

    private fun syncBackgroundMonitoringTelemetry() {
        viewModelScope.launch {
            optimizationState.collect { state ->
                if (state is OptimizationSessionState.Monitoring) {
                    _telemetry.update { cur ->
                        cur.copy(
                            pingMs = state.pingMs ?: cur.pingMs,
                            jitterMs = state.jitterMs ?: cur.jitterMs,
                            packetLossPercent = state.packetLossPercent ?: cur.packetLossPercent,
                            stabilityLabel = state.stabilityLabel,
                            networkInfo = state.networkInfo,
                            optimizedDnsLabel = state.activeDnsLabel,
                        )
                    }
                }
            }
        }
    }

    fun dismissPremiumExpiredDialog() {
        _showPremiumExpiredDialog.value = false
    }

    fun startOptimizationSession(context: Context = appContext) {
        if (_telemetry.value.isOptimizing) return
        if (!_userProfile.value.isCurrentlyPremium) {
            _showPremiumExpiredDialog.value = true
            val msg = if (!_welcomeGiftClaimed.value) {
                "Claim your free 7-day gift in the Bonus tab to unlock Optimization."
            } else {
                "Your Premium pass has expired. Contact the owner or activate a new key."
            }
            _uiBannerMessage.value = msg
            speakIfEnabled(msg)
            return
        }
        val netInfo = telemetryEngine.inspectNetworkConnection(context)
        if (!netInfo.isOnline) {
            _uiBannerMessage.value = "No internet connection detected. Connect to Wi-Fi or mobile data first."
            speakIfEnabled("No internet connection detected.")
            return
        }

        activeBoostJob?.cancel()
        inAppMonitorJob?.cancel()
        activeBoostJob = viewModelScope.launch {
            NetworkMonitorCoordinator.updateState(
                OptimizationSessionState.Optimizing("1/3 Checking network interface...")
            )
            _telemetry.update {
                it.copy(isOptimizing = true, optimizationStepLabel = "1/3 Checking network interface...", errorMessage = null)
            }
            speakIfEnabled("Optimizing and connecting.")
            val targetHost = activeGame.value.probeHost
            val res = telemetryEngine.runOneTapBoost(
                context = context,
                currentProbeHost = targetHost,
                onStep = { step ->
                    NetworkMonitorCoordinator.updateState(OptimizationSessionState.Optimizing(step))
                    _telemetry.update { it.copy(optimizationStepLabel = step) }
                },
                onSelectFastestDns = { fastestPreset ->
                    if (preferences.value.autoDnsBenchmark) {
                        preferencesStore.setDnsPreset(fastestPreset)
                    }
                },
            )

            res.onSuccess { (report, dnsList) ->
                val computedStability = if (report.afterPingMs != null && report.afterJitterMs != null && report.afterLossPercent != null) {
                    NetworkTelemetryEngine.classifyStability(
                        report.afterPingMs,
                        report.afterJitterMs,
                        report.afterLossPercent,
                    )
                } else {
                    "Stable"
                }
                val latestPrefs = preferences.value
                val activeDnsHost = dnsList.firstOrNull { it.latencyMs != null }?.host
                    ?: if (latestPrefs.dnsPreset == DnsPreset.CUSTOM) latestPrefs.customDnsPrimary else latestPrefs.dnsPreset.primary
                val activeDnsLabel = report.fastestDnsLabel
                    ?: if (latestPrefs.dnsPreset == DnsPreset.CUSTOM) "Custom ($activeDnsHost)" else latestPrefs.dnsPreset.label

                val startedAtMs = System.currentTimeMillis()
                val (baseRx, baseTx) = telemetryEngine.readTrafficSnapshot()

                _telemetry.update { cur ->
                    cur.copy(
                        pingMs = report.afterPingMs ?: cur.pingMs,
                        jitterMs = report.afterJitterMs ?: cur.jitterMs,
                        packetLossPercent = report.afterLossPercent ?: cur.packetLossPercent,
                        downloadMbps = report.afterDownloadMbps ?: cur.downloadMbps,
                        uploadMbps = report.afterUploadMbps ?: cur.uploadMbps,
                        stabilityLabel = computedStability,
                        isOptimizing = false,
                        optimizationStepLabel = null,
                        optimizedDnsLabel = activeDnsLabel,
                        baselinePingMs = report.beforePingMs,
                        optimizedPingMs = report.afterPingMs,
                        dnsResults = dnsList,
                        networkInfo = report.networkInfo,
                        latestBoostReport = report,
                        lastMeasuredAtMs = report.timestampMs,
                        errorMessage = null,
                    )
                }

                // Transition IMMEDIATELY to CONNECTED so users never wait on service startup
                NetworkMonitorCoordinator.updateState(
                    OptimizationSessionState.Monitoring(
                        startedAtMs = startedAtMs,
                        networkInfo = report.networkInfo,
                        activeDnsLabel = activeDnsLabel,
                        pingMs = report.afterPingMs,
                        jitterMs = report.afterJitterMs,
                        packetLossPercent = report.afterLossPercent,
                        stabilityLabel = computedStability,
                        rxBytes = 0L,
                        txBytes = 0L,
                    )
                )

                // Try optional foreground notification service without blocking or resetting state
                val serviceAttached = if (latestPrefs.backgroundMonitoringEnabled) {
                    NetworkMonitorCoordinator.startMonitoring(
                        context = context,
                        probeHost = activeDnsHost,
                        activeDnsLabel = activeDnsLabel,
                        showNotification = latestPrefs.notificationsEnabled,
                        skipInitialOptimizing = true,
                    )
                } else {
                    false
                }

                // Keep smooth lightweight in-app live monitoring active even if service is restricted/disabled
                if (!serviceAttached) {
                    startInAppMonitoringLoop(
                        probeHost = activeDnsHost,
                        activeDnsLabel = activeDnsLabel,
                        startedAtMs = startedAtMs,
                        startRx = baseRx,
                        startTx = baseTx,
                    )
                }

                _uiBannerMessage.value = "Connected! Optimized with $activeDnsLabel."
                val afterPingText = report.afterPingMs?.let { "${it.toInt()} milliseconds" } ?: "active"
                speakIfEnabled("Connected. Current ping is $afterPingText.")
            }.onFailure { err ->
                if (err is CancellationException) throw err
                NetworkMonitorCoordinator.updateState(OptimizationSessionState.Idle)
                _telemetry.update {
                    it.copy(
                        isOptimizing = false,
                        optimizationStepLabel = null,
                        errorMessage = err.localizedMessage ?: "Connection check could not complete.",
                    )
                }
                _uiBannerMessage.value = err.localizedMessage ?: "Optimization unavailable offline."
                speakIfEnabled("Could not connect. Please check your internet connection.")
            }
        }
    }

    private fun startInAppMonitoringLoop(
        probeHost: String,
        activeDnsLabel: String,
        startedAtMs: Long,
        startRx: Long,
        startTx: Long,
    ) {
        inAppMonitorJob?.cancel()
        inAppMonitorJob = viewModelScope.launch {
            while (isActive && optimizationState.value is OptimizationSessionState.Monitoring) {
                delay(4000L)
                val info = telemetryEngine.inspectNetworkConnection(appContext)
                if (!info.isOnline) continue
                val probe = telemetryEngine.measurePingJitterLoss(probeHost, 443, sampleCount = 2, connectTimeoutMs = 650)
                val (curRx, curTx) = telemetryEngine.readTrafficSnapshot()
                val cur = optimizationState.value
                if (cur is OptimizationSessionState.Monitoring) {
                    NetworkMonitorCoordinator.updateState(
                        cur.copy(
                            startedAtMs = startedAtMs,
                            networkInfo = info,
                            activeDnsLabel = activeDnsLabel,
                            pingMs = probe.pingMs ?: cur.pingMs,
                            jitterMs = probe.jitterMs ?: cur.jitterMs,
                            packetLossPercent = if (probe.pingMs != null) probe.packetLossPercent else cur.packetLossPercent,
                            stabilityLabel = if (probe.pingMs != null) probe.stabilityLabel else cur.stabilityLabel,
                            rxBytes = (curRx - startRx).coerceAtLeast(0L),
                            txBytes = (curTx - startTx).coerceAtLeast(0L),
                        )
                    )
                }
            }
        }
    }

    fun stopOptimizationSession(context: Context = appContext) {
        activeBoostJob?.cancel()
        activeBoostJob = null
        inAppMonitorJob?.cancel()
        inAppMonitorJob = null
        _telemetry.update {
            it.copy(isOptimizing = false, optimizationStepLabel = null)
        }
        NetworkMonitorCoordinator.stopMonitoring(context)
        speakIfEnabled("Disconnected.")
    }

    fun measureNetworkDiagnostics(targetGame: SupportedGame) {
        measureNetworkDiagnostics(GameRouteItem.fromSupportedGame(targetGame))
    }

    fun measureNetworkDiagnostics(targetGame: GameRouteItem = activeGame.value) {
        if (_telemetry.value.isProbing) return
        viewModelScope.launch {
            val netInfo = telemetryEngine.inspectNetworkConnection(appContext)
            _telemetry.update { it.copy(isProbing = true, errorMessage = null, networkInfo = netInfo) }
            if (!netInfo.isOnline) {
                _telemetry.update {
                    it.copy(
                        isProbing = false,
                        stabilityLabel = "Offline",
                        errorMessage = "Device is offline.",
                    )
                }
                return@launch
            }
            val result = telemetryEngine.measurePingJitterLoss(targetGame.probeHost, targetGame.probePort)
            _telemetry.update { current ->
                current.copy(
                    pingMs = result.pingMs,
                    jitterMs = result.jitterMs,
                    packetLossPercent = result.packetLossPercent,
                    stabilityLabel = result.stabilityLabel,
                    isProbing = false,
                    lastMeasuredAtMs = result.lastMeasuredAtMs,
                    errorMessage = result.errorMessage,
                )
            }
            result.pingMs?.let { p ->
                speakIfEnabled("Ping for ${targetGame.title} is ${p.toInt()} milliseconds. Stability is ${result.stabilityLabel}.")
            }
        }
    }

    fun runSpeedTest() {
        if (_telemetry.value.isSpeedTesting) return
        viewModelScope.launch {
            val netInfo = telemetryEngine.inspectNetworkConnection(appContext)
            if (!netInfo.isOnline) {
                _uiBannerMessage.value = "Cannot run speed test while offline."
                speakIfEnabled("Cannot run speed test while offline.")
                return@launch
            }
            _telemetry.update { it.copy(isSpeedTesting = true, errorMessage = null, networkInfo = netInfo) }
            speakIfEnabled("Running speed test.")
            val res = telemetryEngine.runRealSpeedTest()
            res.onSuccess { (dl, ul) ->
                _telemetry.update {
                    it.copy(
                        downloadMbps = dl,
                        uploadMbps = ul,
                        isSpeedTesting = false,
                        lastMeasuredAtMs = System.currentTimeMillis(),
                    )
                }
                speakIfEnabled(
                    String.format(
                        java.util.Locale.US,
                        "Speed test complete. Download %.1f Mbps, upload %.1f Mbps.",
                        dl,
                        ul,
                    )
                )
            }.onFailure { err ->
                _telemetry.update {
                    it.copy(
                        isSpeedTesting = false,
                        errorMessage = err.localizedMessage ?: "Speed test unavailable",
                    )
                }
            }
        }
    }

    fun runDnsBenchmarkOnly() {
        if (_telemetry.value.isOptimizing) return
        viewModelScope.launch {
            _telemetry.update {
                it.copy(isOptimizing = true, optimizationStepLabel = "Benchmarking DNS resolvers...", errorMessage = null)
            }
            val dnsEntries = telemetryEngine.benchmarkDnsResolvers()
            val fastest = dnsEntries.firstOrNull { it.latencyMs != null }
            val slowest = dnsEntries.mapNotNull { it.latencyMs }.maxOrNull()
            if (fastest != null) {
                if (preferences.value.autoDnsBenchmark) {
                    preferencesStore.setDnsPreset(fastest.preset)
                }
                val probe = telemetryEngine.measurePingJitterLoss(fastest.host, 443, sampleCount = 6)
                _telemetry.update { cur ->
                    cur.copy(
                        pingMs = probe.pingMs,
                        jitterMs = probe.jitterMs,
                        packetLossPercent = probe.packetLossPercent,
                        stabilityLabel = probe.stabilityLabel,
                        isOptimizing = false,
                        optimizationStepLabel = null,
                        optimizedDnsLabel = fastest.preset.label,
                        baselinePingMs = cur.pingMs ?: slowest,
                        optimizedPingMs = probe.pingMs ?: fastest.latencyMs,
                        dnsResults = dnsEntries,
                        lastMeasuredAtMs = System.currentTimeMillis(),
                        errorMessage = probe.errorMessage,
                    )
                }
                _uiBannerMessage.value = "Fastest DNS: ${fastest.preset.label} (${fastest.latencyMs?.toInt()} ms)"
                speakIfEnabled("Fastest DNS is ${fastest.preset.label} at ${fastest.latencyMs?.toInt()} milliseconds.")
            } else {
                _telemetry.update {
                    it.copy(
                        isOptimizing = false,
                        optimizationStepLabel = null,
                        dnsResults = dnsEntries,
                        errorMessage = "DNS benchmark failed: network unreachable.",
                    )
                }
            }
        }
    }

    fun runOneTapBoost(context: Context = appContext) {
        if (_telemetry.value.isOptimizing) return
        viewModelScope.launch {
            _telemetry.update {
                it.copy(isOptimizing = true, optimizationStepLabel = "Checking network...", errorMessage = null)
            }
            val targetHost = preferences.value.selectedGame.probeHost
            val res = telemetryEngine.runOneTapBoost(
                context = context,
                currentProbeHost = targetHost,
                onStep = { step ->
                    _telemetry.update { it.copy(optimizationStepLabel = step) }
                },
                onSelectFastestDns = { fastestPreset ->
                    if (preferences.value.autoDnsBenchmark) {
                        preferencesStore.setDnsPreset(fastestPreset)
                    }
                },
            )
            res.onSuccess { (report, dnsList) ->
                _telemetry.update { cur ->
                    cur.copy(
                        pingMs = report.afterPingMs ?: cur.pingMs,
                        jitterMs = report.afterJitterMs ?: cur.jitterMs,
                        packetLossPercent = report.afterLossPercent ?: cur.packetLossPercent,
                        downloadMbps = report.afterDownloadMbps ?: cur.downloadMbps,
                        uploadMbps = report.afterUploadMbps ?: cur.uploadMbps,
                        stabilityLabel = if (report.afterPingMs != null && report.afterJitterMs != null && report.afterLossPercent != null) {
                            NetworkTelemetryEngine.classifyStability(
                                report.afterPingMs,
                                report.afterJitterMs,
                                report.afterLossPercent,
                            )
                        } else cur.stabilityLabel,
                        isOptimizing = false,
                        optimizationStepLabel = null,
                        optimizedDnsLabel = report.fastestDnsLabel,
                        baselinePingMs = report.beforePingMs,
                        optimizedPingMs = report.afterPingMs,
                        dnsResults = dnsList,
                        networkInfo = report.networkInfo,
                        latestBoostReport = report,
                        lastMeasuredAtMs = report.timestampMs,
                    )
                }
                _uiBannerMessage.value = "One Tap Boost complete. View genuine before-and-after report."
                val afterPingText = report.afterPingMs?.let { "${it.toInt()} milliseconds" } ?: "unavailable"
                speakIfEnabled("One Tap Boost complete. Current ping is $afterPingText.")
            }.onFailure { err ->
                _telemetry.update {
                    it.copy(
                        isOptimizing = false,
                        optimizationStepLabel = null,
                        errorMessage = err.localizedMessage ?: "Optimization check could not complete.",
                    )
                }
                _uiBannerMessage.value = err.localizedMessage ?: "Optimization unavailable offline."
                speakIfEnabled("Optimization could not complete while offline.")
            }
        }
    }

    fun claimWelcomeGift() {
        if (_welcomeGiftClaimed.value) {
            _uiBannerMessage.value = "You have already claimed the 7-day welcome gift on this device."
            return
        }
        localVaultStore.markWelcomeGiftClaimed()
        _welcomeGiftClaimed.value = true
        val updatedProfile = localVaultStore.activateSubscription(
            guestUserId = guestUserId,
            planCode = SubscriptionPlan.ONE_WEEK.code,
            durationDays = 7,
            action = "WELCOME_GIFT",
            note = "7-Day Free Welcome Gift",
        )
        _userProfile.value = updatedProfile
        _subscriptionHistory.value = localVaultStore.loadHistory()
        viewModelScope.launch {
            repository?.adminUpdateUserPremiumDirect(guestUserId, SubscriptionPlan.ONE_WEEK.code, 7)
        }
        _uiBannerMessage.value = "Welcome Gift unlocked! Enjoy 7 Days of Free NET FAST Premium."
        speakIfEnabled("Welcome gift unlocked. You now have 7 days of free NET FAST Premium.")
    }

    fun markBonusTaskVisited(task: BonusTaskItem) {
        val updated = localVaultStore.markBonusVisited(task.id)
        _visitedBonusTaskIds.value = updated
        speakIfEnabled("Task opened. Complete it and return here to claim your free Premium key.")
    }

    fun claimBonusTaskReward(task: BonusTaskItem) {
        if (task.id in _claimedBonusTaskIds.value) {
            _uiBannerMessage.value = "You already claimed the bonus reward for this task."
            return
        }
        val keyDuration = localVaultStore.findLocalKeyDuration(task.rewardKey)
        val durationDays = (keyDuration ?: task.durationDays).coerceIn(1, 3650)
        val updatedProfile = localVaultStore.activateSubscription(
            guestUserId = guestUserId,
            planCode = SubscriptionPlan.CUSTOM.code,
            durationDays = durationDays,
            action = "BONUS_TASK",
            note = "${task.resolvedPlatform.displayName}: ${task.title} ($durationDays days)",
        )
        _claimedBonusTaskIds.value = localVaultStore.markBonusClaimed(task.id)
        _userProfile.value = updatedProfile
        _subscriptionHistory.value = localVaultStore.loadHistory()
        viewModelScope.launch {
            repository?.adminUpdateUserPremiumDirect(guestUserId, SubscriptionPlan.CUSTOM.code, durationDays)
        }
        val dayLabel = if (durationDays == 1) "1 day" else "$durationDays days"
        _uiBannerMessage.value = "Free Bonus unlocked! NET FAST Premium is now active for $dayLabel."
        speakIfEnabled("Free bonus unlocked. NET FAST Premium is now active for $dayLabel.")
    }

    fun redeemActivationKey(rawKey: String) {
        val cleaned = LocalVaultStore.normalizeActivationKey(rawKey)
        if (cleaned.length < 4) {
            _uiBannerMessage.value = "Enter a valid activation key or bonus reward key."
            return
        }

        val matchingBonusTask = _bonusTasks.value.firstOrNull {
            LocalVaultStore.normalizeActivationKey(it.rewardKey) == cleaned
        }
        if (matchingBonusTask != null) {
            if (matchingBonusTask.id in _claimedBonusTaskIds.value) {
                _uiBannerMessage.value = "This bonus reward key was already claimed on this device."
                return
            }
            claimBonusTaskReward(matchingBonusTask)
            return
        }

        if (!LocalVaultStore.ACTIVATION_KEY_REGEX.matches(cleaned)) {
            _uiBannerMessage.value = "Enter a valid key formatted as NF-XXXX-XXXX-XXXX-XXXX."
            return
        }

        viewModelScope.launch {
            _keyRedemptionBusy.value = true
            var activatedPlan: String? = null
            var activatedDays = 0
            var cloudFailureMessage: String? = null

            if (backendApiClient?.isConfigured() == true) {
                val res = backendApiClient.redeemPremiumKey(guestUserId, cleaned)
                res.onSuccess {
                    activatedPlan = it.plan
                    activatedDays = it.durationDays
                }.onFailure { cloudFailureMessage = it.localizedMessage }
            }

            if (activatedPlan == null && repository != null) {
                val fsRes = kotlinx.coroutines.withTimeoutOrNull(12_000L) {
                    repository.redeemKeyDirect(guestUserId, cleaned)
                }
                when {
                    fsRes == null -> {
                        cloudFailureMessage = "Server timeout — check your internet connection and try again."
                    }
                    fsRes.isSuccess -> {
                        val (p, d) = fsRes.getOrThrow()
                        activatedPlan = p
                        activatedDays = d
                    }
                    else -> {
                        cloudFailureMessage = fsRes.exceptionOrNull()?.localizedMessage
                    }
                }
            }

            if (activatedPlan == null) {
                val localRes = localVaultStore.redeemLocalKey(guestUserId, cleaned)
                localRes.onSuccess { (p, d) ->
                    activatedPlan = p
                    activatedDays = d
                }.onFailure { err ->
                    // Keep the more descriptive Firestore message if server already checked it
                    if (cloudFailureMessage.isNullOrBlank()) {
                        cloudFailureMessage = err.localizedMessage
                    }
                }
            }

            _keyRedemptionBusy.value = false

            val finalPlan = activatedPlan
            if (finalPlan != null && activatedDays > 0) {
                val planObj = SubscriptionPlan.fromCode(finalPlan)
                val updated = localVaultStore.activateSubscription(
                    guestUserId = guestUserId,
                    planCode = finalPlan,
                    durationDays = activatedDays,
                    action = "KEY_REDEEMED",
                    note = "${planObj.displayName} ($activatedDays days)",
                )
                _userProfile.value = updated
                _subscriptionHistory.value = localVaultStore.loadHistory()
                _uiBannerMessage.value = "Premium activated! Plan: ${planObj.displayName} ($activatedDays days)."
                speakIfEnabled("NET FAST Premium activated for $activatedDays days.")
            } else {
                _uiBannerMessage.value = cloudFailureMessage ?: "Key activation failed or already redeemed."
            }
        }
    }

    private fun speakIfEnabled(message: String, locale: java.util.Locale = java.util.Locale.US) {
        if (preferences.value.voiceGuidanceEnabled) {
            voiceAssistant?.speak(message, locale = locale, enabled = true)
        }
    }

    fun speakManual(text: String, locale: java.util.Locale) {
        voiceAssistant?.speak(text, locale = locale, enabled = true)
    }

    fun stopVoice() {
        voiceAssistant?.stop()
    }

    fun setDarkTheme(enabled: Boolean) = viewModelScope.launch { preferencesStore.setDarkTheme(enabled) }
    fun setLanguage(code: String) = viewModelScope.launch { preferencesStore.setLanguage(code) }
    fun setNotifications(enabled: Boolean) = viewModelScope.launch { preferencesStore.setNotifications(enabled) }
    fun setGamingMode(enabled: Boolean) = viewModelScope.launch { preferencesStore.setGamingMode(enabled) }
    fun setSelectedGame(game: SupportedGame) = viewModelScope.launch { preferencesStore.setSelectedGame(game) }
    fun selectGame(game: GameRouteItem) = viewModelScope.launch { preferencesStore.setSelectedGameId(game.id) }

    fun addCustomGame(title: String, probeHost: String, probePort: Int, tip: String = "") {
        val cleanTitle = title.trim()
        val cleanHost = probeHost.trim()
        if (cleanTitle.length < 2) {
            _uiBannerMessage.value = "Enter a valid game name (at least 2 characters)."
            return
        }
        if (cleanHost.length < 3) {
            _uiBannerMessage.value = "Enter a valid server host or IP (e.g. 1.1.1.1)."
            return
        }
        val (added, updated) = localVaultStore.addCustomGame(cleanTitle, cleanHost, probePort, tip)
        _userCustomGames.value = updated
        viewModelScope.launch {
            preferencesStore.setSelectedGameId(added.id)
        }
        _uiBannerMessage.value = "Added '${added.title}' to your Gaming Mode list."
        measureNetworkDiagnostics(added)
    }

    fun deleteCustomGame(gameId: String) {
        val updated = localVaultStore.deleteCustomGame(gameId)
        _userCustomGames.value = updated
        if (preferences.value.selectedGameId == gameId) {
            viewModelScope.launch {
                preferencesStore.setSelectedGameId(SupportedGame.PUBG_MOBILE.id)
            }
        }
        _uiBannerMessage.value = "Custom game removed."
    }

    fun importWireGuardConfig(profileName: String, rawConfig: String): Result<WireGuardProfile> {
        if (!_userProfile.value.isCurrentlyPremium) {
            val err = IllegalStateException("Optional WireGuard mode requires an active Premium pass.")
            _uiBannerMessage.value = err.message
            return Result.failure(err)
        }
        val parsed = wireGuardManager.parseAndValidateConfig(profileName, rawConfig)
        parsed.onSuccess { profile ->
            localVaultStore.saveWireGuardProfile(profile)
            _wireGuardProfile.value = profile
            _uiBannerMessage.value = "WireGuard profile '${profile.profileName}' saved."
            speakIfEnabled("WireGuard profile saved and ready.")
        }.onFailure { err ->
            _uiBannerMessage.value = err.localizedMessage ?: "Invalid WireGuard configuration."
        }
        return parsed
    }

    fun clearWireGuardProfile() {
        viewModelScope.launch {
            stopWireGuardTunnel()
            localVaultStore.clearWireGuardProfile()
            _wireGuardProfile.value = null
            _uiBannerMessage.value = "WireGuard profile removed."
        }
    }

    fun prepareWireGuardVpnIntent(context: Context = appContext): Intent? {
        return wireGuardManager.prepareVpnIntent(context)
    }

    fun startWireGuardTunnel() {
        if (!_userProfile.value.isCurrentlyPremium) {
            _uiBannerMessage.value = "Optional WireGuard tunnel requires an active Premium pass."
            return
        }
        val profile = _wireGuardProfile.value
        if (profile == null) {
            _uiBannerMessage.value = "Import or paste a WireGuard .conf profile first."
            return
        }
        viewModelScope.launch {
            speakIfEnabled("Connecting optional WireGuard tunnel.")
            val res = wireGuardManager.connect(profile)
            res.onSuccess {
                wireGuardStatsJob?.cancel()
                wireGuardStatsJob = viewModelScope.launch {
                    while (isActive && wireGuardState.value is WireGuardTunnelState.Connected) {
                        delay(1500L)
                        wireGuardManager.refreshTrafficStats()
                    }
                }
                _uiBannerMessage.value = "WireGuard tunnel connected (${profile.endpointSummary})."
                speakIfEnabled("WireGuard tunnel connected.")
            }.onFailure { err ->
                _uiBannerMessage.value = err.localizedMessage ?: "Could not start WireGuard tunnel."
                speakIfEnabled("Could not start WireGuard tunnel.")
            }
        }
    }

    fun stopWireGuardTunnel() {
        wireGuardStatsJob?.cancel()
        wireGuardStatsJob = null
        viewModelScope.launch {
            wireGuardManager.disconnect()
            _uiBannerMessage.value = "WireGuard tunnel disconnected."
            speakIfEnabled("WireGuard tunnel disconnected.")
        }
    }

    fun setDnsPreset(preset: DnsPreset) = viewModelScope.launch { preferencesStore.setDnsPreset(preset) }
    fun setCustomDns(primary: String, secondary: String) = viewModelScope.launch { preferencesStore.setCustomDns(primary, secondary) }
    fun setBackgroundMonitoring(enabled: Boolean) = viewModelScope.launch { preferencesStore.setBackgroundMonitoring(enabled) }
    fun setAutoDnsBenchmark(enabled: Boolean) = viewModelScope.launch { preferencesStore.setAutoDnsBenchmark(enabled) }
    fun setStabilityAlerts(enabled: Boolean) = viewModelScope.launch { preferencesStore.setStabilityAlerts(enabled) }
    fun setVoiceGuidance(enabled: Boolean) = viewModelScope.launch { preferencesStore.setVoiceGuidance(enabled) }
    fun clearBannerMessage() { _uiBannerMessage.value = null }

    override fun onCleared() {
        super.onCleared()
        activeBoostJob?.cancel()
        inAppMonitorJob?.cancel()
        wireGuardStatsJob?.cancel()
        voiceAssistant?.shutdown()
    }
}
