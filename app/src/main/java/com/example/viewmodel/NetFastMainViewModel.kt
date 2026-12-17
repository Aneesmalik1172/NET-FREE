package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.VoiceAssistantManager
import com.example.data.BackendApiClient
import com.example.data.NetFastRepository
import com.example.model.AccountType
import com.example.model.AppSettingsModel
import com.example.model.DnsPreset
import com.example.model.NetworkTelemetry
import com.example.model.OptimizationSessionState
import com.example.model.PremiumStatus
import com.example.model.SubscriptionHistoryItem
import com.example.model.SubscriptionPlan
import com.example.model.SupportedGame
import com.example.model.UserProfile
import com.example.monitor.NetworkMonitorCoordinator
import com.example.network.NetworkTelemetryEngine
import com.example.security.IdentityManager
import com.example.security.UserAppPreferences
import com.example.security.UserPreferencesStore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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
    private val auth: FirebaseAuth?,
    private val currentAuthUid: String?,
    private val voiceAssistant: VoiceAssistantManager? = VoiceAssistantManager(appContext),
) : ViewModel() {

    val guestUserId: String = identityManager.getOrCreateGuestUserId()

    val preferences: StateFlow<UserAppPreferences> = preferencesStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserAppPreferences())

    private val _userProfile = MutableStateFlow(
        UserProfile(
            userId = guestUserId,
            accountType = if (currentAuthUid != null) AccountType.GOOGLE_LINKED.code else AccountType.GUEST.code,
            premiumStatus = PremiumStatus.FREE.code,
            activePlan = SubscriptionPlan.NONE.code,
        )
    )
    val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    private val _appSettings = MutableStateFlow(AppSettingsModel())
    val appSettings: StateFlow<AppSettingsModel> = _appSettings.asStateFlow()

    private val _subscriptionHistory = MutableStateFlow<List<SubscriptionHistoryItem>>(emptyList())
    val subscriptionHistory: StateFlow<List<SubscriptionHistoryItem>> = _subscriptionHistory.asStateFlow()

    val optimizationState: StateFlow<OptimizationSessionState> = NetworkMonitorCoordinator.state

    private val _telemetry = MutableStateFlow(
        NetworkTelemetry(networkInfo = telemetryEngine.inspectNetworkConnection(appContext))
    )
    val telemetry: StateFlow<NetworkTelemetry> = _telemetry.asStateFlow()

    private val _keyRedemptionBusy = MutableStateFlow(false)
    val keyRedemptionBusy: StateFlow<Boolean> = _keyRedemptionBusy.asStateFlow()

    private val _uiBannerMessage = MutableStateFlow<String?>(null)
    val uiBannerMessage: StateFlow<String?> = _uiBannerMessage.asStateFlow()

    init {
        startLiveTrafficAndConnectivityMonitor()
        syncBackgroundMonitoringTelemetry()
        if (currentAuthUid != null && repository != null) {
            initializeAuthenticatedStreams(currentAuthUid, repository)
        }
    }

    private fun initializeAuthenticatedStreams(uid: String, repo: NetFastRepository) {
        viewModelScope.launch {
            val email = auth?.currentUser?.email
            repo.ensureUserProfile(guestUserId, email)
            backendApiClient?.registerGuestUser(guestUserId)
            backendApiClient?.checkSubscriptionExpiry()
        }

        viewModelScope.launch {
            repo.observeUserProfile(uid)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    _uiBannerMessage.value = (fsErr ?: error).message ?: "Failed to sync profile"
                }
                .collect { profile ->
                    if (profile != null) {
                        _userProfile.value = profile
                    }
                }
        }

        viewModelScope.launch {
            repo.observeAppSettings()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { settings ->
                    _appSettings.value = settings
                    if (settings.cloudFunctionsBaseUrl.isNotBlank()) {
                        backendApiClient?.dynamicBaseUrl = settings.cloudFunctionsBaseUrl
                    }
                }
        }

        viewModelScope.launch {
            repo.observeSubscriptionHistory(uid)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { items ->
                    _subscriptionHistory.value = items
                }
        }
    }

    private fun startLiveTrafficAndConnectivityMonitor() {
        viewModelScope.launch {
            var (prevRx, prevTx) = telemetryEngine.readTrafficSnapshot()
            while (isActive) {
                delay(1000L)
                val netInfo = telemetryEngine.inspectNetworkConnection(appContext)
                if (!_telemetry.value.isSpeedTesting && !_telemetry.value.isOptimizing) {
                    val (curRx, curTx) = telemetryEngine.readTrafficSnapshot()
                    val dlMbps = ((curRx - prevRx).coerceAtLeast(0L) * 8.0) / 1_000_000.0
                    val ulMbps = ((curTx - prevTx).coerceAtLeast(0L) * 8.0) / 1_000_000.0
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

    fun startOptimizationSession(context: Context) {
        val prefs = preferences.value
        val netInfo = telemetryEngine.inspectNetworkConnection(context)
        if (!netInfo.isOnline) {
            _uiBannerMessage.value = "No internet connection detected. Connect to Wi-Fi or mobile data first."
            speakIfEnabled("No internet connection detected.")
            return
        }
        val activeDnsHost = if (prefs.dnsPreset == DnsPreset.CUSTOM) prefs.customDnsPrimary else prefs.dnsPreset.primary
        val activeDnsLabel = if (prefs.dnsPreset == DnsPreset.CUSTOM) "Custom ($activeDnsHost)" else prefs.dnsPreset.label

        if (prefs.backgroundMonitoringEnabled) {
            NetworkMonitorCoordinator.startMonitoring(
                context = context,
                probeHost = activeDnsHost,
                activeDnsLabel = activeDnsLabel,
                showNotification = prefs.notificationsEnabled,
            )
            speakIfEnabled("Network optimization and stability monitoring started.")
        } else {
            runOneTapBoost(context)
        }
    }

    fun stopOptimizationSession(context: Context) {
        NetworkMonitorCoordinator.stopMonitoring(context)
        speakIfEnabled("Network monitoring stopped.")
    }

    fun measureNetworkDiagnostics(targetGame: SupportedGame = preferences.value.selectedGame) {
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
                speakIfEnabled("Ping is ${p.toInt()} milliseconds. Stability is ${result.stabilityLabel}.")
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

    /**
     * Benchmarks public DNS resolvers only and applies the lowest-latency preset.
     */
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

    /**
     * Executes the complete 7-step One Tap Boost flow with genuine before-and-after metrics.
     */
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

    fun redeemActivationKey(rawKey: String) {
        val cleaned = rawKey.trim().uppercase()
        if (!Regex("^NF-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$").matches(cleaned)) {
            _uiBannerMessage.value = "Enter a valid key formatted as NF-XXXX-XXXX-XXXX-XXXX."
            return
        }
        if (currentAuthUid == null || backendApiClient == null) {
            _uiBannerMessage.value = "Sign in with Google first so your Premium activation is securely verified on the server."
            return
        }
        viewModelScope.launch {
            _keyRedemptionBusy.value = true
            val res = backendApiClient.redeemPremiumKey(_userProfile.value.userId, cleaned)
            _keyRedemptionBusy.value = false
            res.onSuccess { redeemed ->
                val plan = SubscriptionPlan.fromCode(redeemed.plan)
                _uiBannerMessage.value = "Premium activated! Plan: ${plan.displayName} (${redeemed.durationDays} days)."
                speakIfEnabled("NET FAST Premium activated for ${redeemed.durationDays} days.")
            }.onFailure { err ->
                _uiBannerMessage.value = err.localizedMessage ?: "Key activation failed."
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
    fun setDnsPreset(preset: DnsPreset) = viewModelScope.launch { preferencesStore.setDnsPreset(preset) }
    fun setCustomDns(primary: String, secondary: String) = viewModelScope.launch { preferencesStore.setCustomDns(primary, secondary) }
    fun setBackgroundMonitoring(enabled: Boolean) = viewModelScope.launch { preferencesStore.setBackgroundMonitoring(enabled) }
    fun setAutoDnsBenchmark(enabled: Boolean) = viewModelScope.launch { preferencesStore.setAutoDnsBenchmark(enabled) }
    fun setStabilityAlerts(enabled: Boolean) = viewModelScope.launch { preferencesStore.setStabilityAlerts(enabled) }
    fun setVoiceGuidance(enabled: Boolean) = viewModelScope.launch { preferencesStore.setVoiceGuidance(enabled) }
    fun clearBannerMessage() { _uiBannerMessage.value = null }

    override fun onCleared() {
        super.onCleared()
        voiceAssistant?.shutdown()
    }
}
