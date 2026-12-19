package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackendApiClient
import com.example.data.GeneratedKeyResult
import com.example.data.NetFastRepository
import com.example.model.AdminAuditLog
import com.example.model.AppSettingsModel
import com.example.model.BonusPlatform
import com.example.model.BonusTaskItem
import com.example.model.DashboardStatistics
import com.example.model.GameRouteItem
import com.example.model.GameSource
import com.example.model.KeyRedemptionMode
import com.example.model.PremiumKeyRecord
import com.example.model.SubscriptionPlan
import com.example.model.UserProfile
import com.example.security.LocalVaultStore
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Date

class AdminViewModel(
    private val repository: NetFastRepository?,
    private val backendApiClient: BackendApiClient?,
    private val localVaultStore: LocalVaultStore,
    private val currentDeviceUserId: String,
) : ViewModel() {

    private val _sessionToken = MutableStateFlow<String?>(null)
    val sessionToken: StateFlow<String?> = _sessionToken.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _adminMessage = MutableStateFlow<String?>(null)
    val adminMessage: StateFlow<String?> = _adminMessage.asStateFlow()

    private val _lastGeneratedKey = MutableStateFlow<GeneratedKeyResult?>(null)
    val lastGeneratedKey: StateFlow<GeneratedKeyResult?> = _lastGeneratedKey.asStateFlow()

    private val _userSearchQuery = MutableStateFlow("")
    val userSearchQuery: StateFlow<String> = _userSearchQuery.asStateFlow()

    private val _users = MutableStateFlow<List<UserProfile>>(emptyList())
    val filteredUsers: StateFlow<List<UserProfile>> = combine(_users, _userSearchQuery) { list, query ->
        val q = query.trim().uppercase()
        if (q.isBlank()) list else list.filter { it.userId.uppercase().contains(q) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _keys = MutableStateFlow<List<PremiumKeyRecord>>(localVaultStore.loadLocalKeyRecords())
    val keys: StateFlow<List<PremiumKeyRecord>> = _keys.asStateFlow()

    private val _bonusTasks = MutableStateFlow<List<BonusTaskItem>>(localVaultStore.loadBonusTasks())
    val bonusTasks: StateFlow<List<BonusTaskItem>> = _bonusTasks.asStateFlow()

    private val _adminGames = MutableStateFlow<List<GameRouteItem>>(localVaultStore.loadAdminGames())
    val adminGames: StateFlow<List<GameRouteItem>> = _adminGames.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AdminAuditLog>>(emptyList())
    val auditLogs: StateFlow<List<AdminAuditLog>> = _auditLogs.asStateFlow()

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

    private val _unsyncedKeyHashes = MutableStateFlow<Set<String>>(localVaultStore.loadUnsyncedKeyHashes())
    val unsyncedKeyHashes: StateFlow<Set<String>> = _unsyncedKeyHashes.asStateFlow()

    private val _unsyncedBonusIds = MutableStateFlow<Set<String>>(localVaultStore.loadUnsyncedBonusIds())
    val unsyncedBonusIds: StateFlow<Set<String>> = _unsyncedBonusIds.asStateFlow()

    private val _unsyncedUpdatePopup = MutableStateFlow(localVaultStore.isUpdatePopupSyncPending())
    val unsyncedUpdatePopup: StateFlow<Boolean> = _unsyncedUpdatePopup.asStateFlow()

    private val _cloudConnected = MutableStateFlow(repository != null)
    val cloudConnected: StateFlow<Boolean> = _cloudConnected.asStateFlow()

    val statistics: StateFlow<DashboardStatistics> = combine(_users, _keys) { users, keys ->
        val now = System.currentTimeMillis()
        var free = 0
        var premium = 0
        var expired = 0
        users.forEach { u ->
            val expMs = u.subscriptionExpiry?.toDate()?.time ?: 0L
            if (u.premiumStatus == "PREMIUM" && (expMs == 0L || expMs > now)) {
                premium++
            } else {
                free++
                if (expMs in 1..now) expired++
            }
        }
        DashboardStatistics(
            totalUsers = users.size,
            freeUsers = free,
            premiumUsers = premium,
            expiredSubscriptions = expired,
            activeKeys = keys.count { it.status == "UNUSED" || it.isSharedPerUser },
            redeemedKeys = keys.count { it.status == "REDEEMED" && !it.isSharedPerUser },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardStatistics())

    fun loginWithPassword(password: String) {
        val trimmed = password.trim()
        if (trimmed.isEmpty()) {
            _adminMessage.value = "Enter your owner admin password."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            var verifiedToken: String? = null
            var backendError: String? = null

            if (backendApiClient?.isConfigured() == true) {
                val res = backendApiClient.adminLogin(trimmed)
                res.onSuccess { login ->
                    verifiedToken = login.sessionToken
                }.onFailure { err ->
                    backendError = err.localizedMessage
                }
            }

            if (verifiedToken == null && localVaultStore.verifyAdminPassword(trimmed)) {
                verifiedToken = "local_owner_session"
            }

            _isBusy.value = false

            if (verifiedToken != null) {
                _sessionToken.value = verifiedToken
                _adminMessage.value = null
                startAdminListeners()
            } else {
                _adminMessage.value = backendError ?: "Incorrect owner admin password."
            }
        }
    }

    fun changeAdminPassword(currentPassword: String, newPassword: String) {
        if (!localVaultStore.verifyAdminPassword(currentPassword.trim())) {
            _adminMessage.value = "Current password is incorrect."
            return
        }
        if (newPassword.trim().length < 6) {
            _adminMessage.value = "New password must be at least 6 characters."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val token = _sessionToken.value
            if (token != null && token != "local_owner_session" && backendApiClient?.isConfigured() == true) {
                backendApiClient.adminChangePassword(token, currentPassword.trim(), newPassword.trim())
            }
            localVaultStore.updateAdminPassword(newPassword.trim())
            _isBusy.value = false
            _adminMessage.value = "Admin password updated successfully."
        }
    }

    private fun startAdminListeners() {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.observeAllUsersForAdmin()
                .catch { handleStreamError(it) }
                .collect { _users.value = it }
        }
        viewModelScope.launch {
            repo.observePremiumKeysForAdmin()
                .catch { handleStreamError(it) }
                .collect { remoteKeys ->
                    val merged = (remoteKeys + localVaultStore.loadLocalKeyRecords())
                        .distinctBy { it.keyHash }
                    _keys.value = merged
                }
        }
        viewModelScope.launch {
            repo.observeBonusTasksWithMeta()
                .catch { handleStreamError(it) }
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
        // Automatically retry any pending local keys or bonus tasks when Admin opens panel
        retryPendingCloudSync(silent = true)
        viewModelScope.launch {
            repo.observeAdminGames()
                .catch { handleStreamError(it) }
                .collect { remoteGames ->
                    val merged = (remoteGames + localVaultStore.loadAdminGames())
                        .distinctBy { it.id.ifBlank { "${it.title}_${it.probeHost}_${it.probePort}" } }
                    localVaultStore.saveAdminGames(merged)
                    _adminGames.value = merged
                }
        }
        viewModelScope.launch {
            repo.observeAuditLogsForAdmin()
                .catch { handleStreamError(it) }
                .collect { _auditLogs.value = it }
        }
        viewModelScope.launch {
            repo.observeAppSettingsWithMeta()
                .catch { handleStreamError(it) }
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
                }
        }
    }

    private fun handleStreamError(error: Throwable) {
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        _adminMessage.value = (fsErr ?: error).message ?: "Admin data sync notice"
    }

    fun setUserSearchQuery(query: String) {
        _userSearchQuery.value = query
    }

    private suspend fun syncKeyToCloudWithRetry(record: PremiumKeyRecord): Result<Unit> {
        val repo = repository
            ?: return Result.failure(IllegalStateException("Cloud database unavailable on this build."))
        val first = withTimeoutOrNull(10_000L) { repo.saveGeneratedKeyDirect(record) }
        if (first != null && first.isSuccess) return first
        val retry = withTimeoutOrNull(10_000L) { repo.saveGeneratedKeyDirect(record) }
        return retry ?: Result.failure(IllegalStateException("Cloud sync timed out. Check internet connection."))
    }

    private suspend fun syncBonusToCloudWithRetry(task: BonusTaskItem): Result<Unit> {
        val repo = repository
            ?: return Result.failure(IllegalStateException("Cloud database unavailable on this build."))
        val first = withTimeoutOrNull(10_000L) { repo.saveBonusTask(task) }
        if (first != null && first.isSuccess) return first
        val retry = withTimeoutOrNull(10_000L) { repo.saveBonusTask(task) }
        return retry ?: Result.failure(IllegalStateException("Cloud sync timed out. Check internet connection."))
    }

    private suspend fun syncAppSettingsToCloudWithRetry(settings: AppSettingsModel): Result<Unit> {
        val repo = repository
            ?: return Result.failure(IllegalStateException("Cloud database unavailable on this build."))
        val first = withTimeoutOrNull(10_000L) { repo.adminSaveAppSettingsDirect(settings) }
        if (first != null && first.isSuccess) return first
        val retry = withTimeoutOrNull(10_000L) { repo.adminSaveAppSettingsDirect(settings) }
        return retry ?: Result.failure(IllegalStateException("Cloud sync timed out. Check internet connection."))
    }

    fun retryPendingCloudSync(silent: Boolean = false) {
        val repo = repository ?: run {
            if (!silent) _adminMessage.value = "Cloud database unavailable right now."
            return
        }
        viewModelScope.launch {
            if (!silent) _isBusy.value = true
            var syncedKeys = 0
            var failedKeys = 0
            val pendingKeyHashes = localVaultStore.loadUnsyncedKeyHashes()
            if (pendingKeyHashes.isNotEmpty()) {
                val allLocalKeys = localVaultStore.loadLocalKeyRecords()
                pendingKeyHashes.forEach { hash ->
                    val rec = allLocalKeys.firstOrNull { it.keyHash == hash }
                    if (rec != null) {
                        val res = withTimeoutOrNull(10_000L) { repo.saveGeneratedKeyDirect(rec) }
                        if (res?.isSuccess == true) {
                            localVaultStore.markKeySynced(hash)
                            syncedKeys++
                        } else {
                            failedKeys++
                        }
                    } else {
                        localVaultStore.markKeySynced(hash)
                    }
                }
                _unsyncedKeyHashes.value = localVaultStore.loadUnsyncedKeyHashes()
            }

            var syncedBonus = 0
            var failedBonus = 0
            val pendingBonusIds = localVaultStore.loadUnsyncedBonusIds()
            if (pendingBonusIds.isNotEmpty()) {
                val allLocalBonus = localVaultStore.loadBonusTasks()
                pendingBonusIds.forEach { id ->
                    val task = allLocalBonus.firstOrNull { it.id == id }
                    if (task != null) {
                        val res = withTimeoutOrNull(10_000L) { repo.saveBonusTask(task) }
                        if (res?.isSuccess == true) {
                            localVaultStore.markBonusSynced(id)
                            syncedBonus++
                        } else {
                            failedBonus++
                        }
                    } else {
                        localVaultStore.markBonusSynced(id)
                    }
                }
                _unsyncedBonusIds.value = localVaultStore.loadUnsyncedBonusIds()
            }

            var syncedPopup = 0
            var failedPopup = 0
            if (localVaultStore.isUpdatePopupSyncPending()) {
                val cached = localVaultStore.loadUpdatePopupCache()
                if (cached != null) {
                    val toSync = _appSettings.value.copy(
                        updatePopupEnabled = cached.enabled,
                        updatePopupMessage = cached.message,
                        updatePopupUrl = cached.url,
                        updatePopupUpdatedAtMs = cached.updatedAtMs,
                    )
                    val res = withTimeoutOrNull(10_000L) { repo.adminSaveAppSettingsDirect(toSync) }
                    if (res?.isSuccess == true) {
                        localVaultStore.setUpdatePopupSyncPending(false)
                        _unsyncedUpdatePopup.value = false
                        syncedPopup = 1
                    } else {
                        failedPopup = 1
                    }
                } else {
                    localVaultStore.setUpdatePopupSyncPending(false)
                    _unsyncedUpdatePopup.value = false
                }
            }

            val totalSynced = syncedKeys + syncedBonus + syncedPopup
            val totalFailed = failedKeys + failedBonus + failedPopup
            if (!silent) {
                _isBusy.value = false
                _adminMessage.value = when {
                    totalFailed == 0 && totalSynced > 0 ->
                        "Synced $syncedKeys key(s), $syncedBonus bonus task(s)" +
                            (if (syncedPopup > 0) ", and update popup" else "") +
                            " to cloud for all users!"
                    totalFailed == 0 ->
                        "All keys, bonus tasks, and update popup are synced to cloud."
                    else ->
                        "Sync partial: $failedKeys key(s), $failedBonus bonus task(s)" +
                            (if (failedPopup > 0) ", and update popup" else "") +
                            " still pending. Check internet and retry."
                }
            } else if (totalSynced > 0) {
                _adminMessage.value = "Auto-synced $syncedKeys key(s), $syncedBonus bonus task(s)" +
                    (if (syncedPopup > 0) ", & update popup" else "") +
                    " to cloud."
            }
        }
    }

    fun generateKey(plan: SubscriptionPlan) {
        val token = _sessionToken.value ?: "local_owner_session"
        viewModelScope.launch {
            _isBusy.value = true
            var generated: GeneratedKeyResult? = null
            if (token != "local_owner_session" && backendApiClient?.isConfigured() == true) {
                withTimeoutOrNull(4500L) {
                    backendApiClient.generatePremiumKey(token, plan.code).onSuccess { generated = it }
                }
            }
            var cloudStatusNote: String
            if (generated == null) {
                val (rawKey, record) = localVaultStore.generateLocalKey(
                    planCode = plan.code,
                    durationDays = plan.durationDays,
                    redemptionMode = KeyRedemptionMode.SINGLE_USE,
                )
                generated = GeneratedKeyResult(
                    rawKey = rawKey,
                    keyHash = record.keyHash,
                    keyPreview = record.keyPreview,
                    plan = record.plan,
                    durationDays = record.durationDays.toInt(),
                )
                _keys.value = (listOf(record) + _keys.value).distinctBy { it.keyHash }
                _lastGeneratedKey.value = generated
                val syncResult = syncKeyToCloudWithRetry(record)
                if (syncResult.isSuccess) {
                    localVaultStore.markKeySynced(record.keyHash)
                    cloudStatusNote = "Synced to cloud — works on ALL phones!"
                } else {
                    localVaultStore.markKeySyncPending(record.keyHash)
                    val reason = syncResult.exceptionOrNull()?.localizedMessage ?: "offline"
                    cloudStatusNote = "Saved locally ONLY ($reason). Tap Retry Sync before sharing!"
                }
                _unsyncedKeyHashes.value = localVaultStore.loadUnsyncedKeyHashes()
            } else {
                _lastGeneratedKey.value = generated
                cloudStatusNote = "Synced via cloud backend — works on ALL phones!"
            }
            _isBusy.value = false
            _adminMessage.value = "Generated 1-time ${plan.displayName} key. $cloudStatusNote"
        }
    }

    fun generateCustomDaysKey(days: Int) {
        val token = _sessionToken.value ?: "local_owner_session"
        if (days !in 1..3650) {
            _adminMessage.value = "Enter custom days between 1 and 3650."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            var generated: GeneratedKeyResult? = null
            if (token != "local_owner_session" && backendApiClient?.isConfigured() == true) {
                withTimeoutOrNull(4500L) {
                    backendApiClient.generatePremiumKey(token, SubscriptionPlan.CUSTOM.code, customDays = days)
                        .onSuccess { generated = it }
                }
            }
            var cloudStatusNote: String
            if (generated == null) {
                val (rawKey, record) = localVaultStore.generateLocalKey(
                    planCode = SubscriptionPlan.CUSTOM.code,
                    durationDays = days,
                    redemptionMode = KeyRedemptionMode.ONCE_PER_USER,
                )
                generated = GeneratedKeyResult(
                    rawKey = rawKey,
                    keyHash = record.keyHash,
                    keyPreview = record.keyPreview,
                    plan = record.plan,
                    durationDays = record.durationDays.toInt(),
                )
                _keys.value = (listOf(record) + _keys.value).distinctBy { it.keyHash }
                _lastGeneratedKey.value = generated
                val syncResult = syncKeyToCloudWithRetry(record)
                if (syncResult.isSuccess) {
                    localVaultStore.markKeySynced(record.keyHash)
                    cloudStatusNote = "Synced to cloud — ALL users can redeem 1x per ID!"
                } else {
                    localVaultStore.markKeySyncPending(record.keyHash)
                    val reason = syncResult.exceptionOrNull()?.localizedMessage ?: "offline"
                    cloudStatusNote = "Saved locally ONLY ($reason). Tap Retry Sync before sharing!"
                }
                _unsyncedKeyHashes.value = localVaultStore.loadUnsyncedKeyHashes()
            } else {
                _lastGeneratedKey.value = generated
                cloudStatusNote = "Synced via cloud backend — ALL users can redeem 1x per ID!"
            }
            _isBusy.value = false
            val label = if (days == 1) "1 Day" else "$days Days"
            _adminMessage.value = "Generated Shared ($label) key. $cloudStatusNote"
        }
    }

    fun saveBonusTask(
        platform: BonusPlatform,
        title: String,
        rawUrl: String,
        rewardKey: String,
        durationDays: Int,
    ) {
        val trimmedUrl = rawUrl.trim()
        val trimmedKey = LocalVaultStore.normalizeActivationKey(rewardKey)
        if (trimmedUrl.isBlank()) {
            _adminMessage.value = "Enter a YouTube, Facebook, TikTok, Instagram, or WhatsApp link."
            return
        }
        if (trimmedKey.length < 4) {
            _adminMessage.value = "Enter a valid reward key (at least 4 characters)."
            return
        }
        val normalizedUrl = if (trimmedUrl.startsWith("http://", ignoreCase = true) ||
            trimmedUrl.startsWith("https://", ignoreCase = true)
        ) {
            trimmedUrl
        } else {
            "https://$trimmedUrl"
        }
        val safeTitle = title.trim().ifBlank { platform.defaultTaskTitle }.take(120)
        val safeDays = (localVaultStore.findLocalKeyDuration(trimmedKey) ?: durationDays).coerceIn(1, 3650)
        val taskId = "bonus_${System.currentTimeMillis()}"
        val task = BonusTaskItem(
            id = taskId,
            platform = platform.code,
            title = safeTitle,
            url = normalizedUrl.take(500),
            rewardKey = trimmedKey.take(64),
            durationDays = safeDays,
            active = true,
            createdAt = Timestamp(Date()),
        )

        viewModelScope.launch {
            _isBusy.value = true
            _bonusTasks.value = localVaultStore.addOrUpdateBonusTask(task)
            val syncResult = syncBonusToCloudWithRetry(task)
            if (syncResult.isSuccess) {
                localVaultStore.markBonusSynced(taskId)
                _adminMessage.value = "Bonus task published live to ALL users on every device!"
            } else {
                localVaultStore.markBonusSyncPending(taskId)
                val reason = syncResult.exceptionOrNull()?.localizedMessage ?: "offline"
                _adminMessage.value = "Saved locally ONLY ($reason). Tap Retry Sync so other devices can see it!"
            }
            _unsyncedBonusIds.value = localVaultStore.loadUnsyncedBonusIds()
            _isBusy.value = false
        }
    }

    fun deleteBonusTask(taskId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _bonusTasks.value = localVaultStore.deleteBonusTask(taskId)
            localVaultStore.markBonusSynced(taskId)
            _unsyncedBonusIds.value = localVaultStore.loadUnsyncedBonusIds()
            val delResult = withTimeoutOrNull(10_000L) { repository?.deleteBonusTask(taskId) }
            _isBusy.value = false
            _adminMessage.value = if (delResult?.isSuccess == true) {
                "Bonus task deleted from all devices."
            } else {
                "Bonus task deleted locally (cloud delete pending)."
            }
        }
    }

    fun saveAdminGame(
        title: String,
        probeHost: String,
        probePort: Int,
        tip: String = "",
    ) {
        val cleanTitle = title.trim()
        val cleanHost = probeHost.trim()
        if (cleanTitle.length < 2) {
            _adminMessage.value = "Enter a game title (at least 2 characters)."
            return
        }
        if (cleanHost.length < 3) {
            _adminMessage.value = "Enter a valid probe host or IP address (e.g. 1.1.1.1)."
            return
        }
        val safePort = probePort.coerceIn(1, 65535)
        val game = GameRouteItem(
            id = "admin_game_${System.currentTimeMillis()}",
            title = cleanTitle.take(80),
            probeHost = cleanHost.take(120),
            probePort = safePort,
            tip = tip.trim().take(250),
            source = GameSource.ADMIN.code,
            createdAt = Timestamp(Date()),
        )
        viewModelScope.launch {
            _isBusy.value = true
            _adminGames.value = localVaultStore.addOrUpdateAdminGame(game)
            repository?.saveAdminGame(game)
            _isBusy.value = false
            _adminMessage.value = "Published '${game.title}' to all users' Gaming tab!"
        }
    }

    fun deleteAdminGame(gameId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _adminGames.value = localVaultStore.deleteAdminGame(gameId)
            repository?.deleteAdminGame(gameId)
            _isBusy.value = false
            _adminMessage.value = "Game removed from published list."
        }
    }

    fun clearLastGeneratedKey() {
        _lastGeneratedKey.value = null
    }

    fun activatePremiumDirectly(targetUserId: String, plan: SubscriptionPlan) {
        val cleanedId = targetUserId.trim().uppercase()
        val token = _sessionToken.value ?: "local_owner_session"
        viewModelScope.launch {
            _isBusy.value = true
            if (token != "local_owner_session" && backendApiClient?.isConfigured() == true) {
                withTimeoutOrNull(4500L) { backendApiClient.activatePremiumDirectly(token, cleanedId, plan.code) }
            }
            withTimeoutOrNull(4500L) { repository?.adminUpdateUserPremiumDirect(cleanedId, plan.code, plan.durationDays) }
            if (cleanedId == currentDeviceUserId) {
                localVaultStore.activateSubscription(
                    guestUserId = cleanedId,
                    planCode = plan.code,
                    durationDays = plan.durationDays,
                    action = "ADMIN_ACTIVATED",
                    note = "Direct activation by Owner",
                )
            }
            _isBusy.value = false
            _adminMessage.value = "Activated ${plan.displayName} for $cleanedId."
        }
    }

    fun extendPremium(targetUserId: String, plan: SubscriptionPlan) {
        val cleanedId = targetUserId.trim().uppercase()
        val token = _sessionToken.value ?: "local_owner_session"
        viewModelScope.launch {
            _isBusy.value = true
            if (token != "local_owner_session" && backendApiClient?.isConfigured() == true) {
                withTimeoutOrNull(4500L) { backendApiClient.extendPremium(token, cleanedId, plan.code) }
            }
            withTimeoutOrNull(4500L) { repository?.adminUpdateUserPremiumDirect(cleanedId, plan.code, plan.durationDays) }
            if (cleanedId == currentDeviceUserId) {
                localVaultStore.activateSubscription(
                    guestUserId = cleanedId,
                    planCode = plan.code,
                    durationDays = plan.durationDays,
                    action = "ADMIN_EXTENDED",
                    note = "Extended by ${plan.displayName}",
                )
            }
            _isBusy.value = false
            _adminMessage.value = "Extended $cleanedId by ${plan.displayName}."
        }
    }

    fun revokePremium(targetUserId: String) {
        val cleanedId = targetUserId.trim().uppercase()
        val token = _sessionToken.value ?: "local_owner_session"
        viewModelScope.launch {
            _isBusy.value = true
            if (token != "local_owner_session" && backendApiClient?.isConfigured() == true) {
                withTimeoutOrNull(4500L) { backendApiClient.revokePremium(token, cleanedId) }
            }
            withTimeoutOrNull(4500L) { repository?.adminUpdateUserPremiumDirect(cleanedId, SubscriptionPlan.NONE.code, null) }
            if (cleanedId == currentDeviceUserId) {
                localVaultStore.revokeSubscription(cleanedId)
            }
            _isBusy.value = false
            _adminMessage.value = "Revoked Premium for $cleanedId."
        }
    }

    fun saveUpdatePopup(
        enabled: Boolean,
        message: String,
        rawUrl: String,
    ) {
        val safeMessage = message.trim().take(1200)
        val trimmedUrl = rawUrl.trim().take(600)
        if (enabled && safeMessage.isBlank()) {
            _adminMessage.value = "Enter an update message before enabling the popup."
            return
        }
        if (enabled && trimmedUrl.isBlank()) {
            _adminMessage.value = "Enter the update download link to place inside the Update button."
            return
        }
        val normalizedUrl = if (trimmedUrl.isBlank()) {
            ""
        } else if (trimmedUrl.startsWith("http://", ignoreCase = true) ||
            trimmedUrl.startsWith("https://", ignoreCase = true)
        ) {
            trimmedUrl
        } else {
            "https://$trimmedUrl".take(600)
        }
        val timestampMs = System.currentTimeMillis()
        val updated = _appSettings.value.copy(
            updatePopupEnabled = enabled,
            updatePopupMessage = safeMessage,
            updatePopupUrl = normalizedUrl,
            updatePopupUpdatedAtMs = timestampMs,
        )

        viewModelScope.launch {
            _isBusy.value = true
            localVaultStore.saveUpdatePopupCache(
                enabled = enabled,
                message = safeMessage,
                url = normalizedUrl,
                updatedAtMs = timestampMs,
            )
            _appSettings.value = updated
            val syncResult = syncAppSettingsToCloudWithRetry(updated)
            if (syncResult.isSuccess) {
                localVaultStore.setUpdatePopupSyncPending(false)
                _unsyncedUpdatePopup.value = false
                _adminMessage.value = if (enabled) {
                    "Update popup broadcast LIVE to ALL users on every device!"
                } else {
                    "Update popup turned OFF on all user devices."
                }
            } else {
                localVaultStore.setUpdatePopupSyncPending(true)
                _unsyncedUpdatePopup.value = true
                val reason = syncResult.exceptionOrNull()?.localizedMessage ?: "offline"
                _adminMessage.value = "Saved locally ONLY ($reason). Tap Retry Sync so all devices receive it!"
            }
            _isBusy.value = false
        }
    }

    fun saveAppSettings(
        settings: AppSettingsModel,
        ownerWhatsApp: String? = null,
        ownerEmail: String? = null,
    ) {
        val token = _sessionToken.value ?: "local_owner_session"
        val current = _appSettings.value
        val mergedSettings = settings.copy(
            updatePopupEnabled = if (settings.updatePopupUpdatedAtMs >= current.updatePopupUpdatedAtMs) {
                settings.updatePopupEnabled
            } else {
                current.updatePopupEnabled
            },
            updatePopupMessage = if (settings.updatePopupUpdatedAtMs >= current.updatePopupUpdatedAtMs) {
                settings.updatePopupMessage
            } else {
                current.updatePopupMessage
            },
            updatePopupUrl = if (settings.updatePopupUpdatedAtMs >= current.updatePopupUpdatedAtMs) {
                settings.updatePopupUrl
            } else {
                current.updatePopupUrl
            },
            updatePopupUpdatedAtMs = maxOf(settings.updatePopupUpdatedAtMs, current.updatePopupUpdatedAtMs),
        )
        viewModelScope.launch {
            _isBusy.value = true
            if (token != "local_owner_session" && backendApiClient?.isConfigured() == true) {
                withTimeoutOrNull(4500L) {
                    backendApiClient.updateAppSettings(
                        sessionToken = token,
                        ownerName = mergedSettings.ownerName,
                        ownerTitle = mergedSettings.ownerTitle,
                        announcement = mergedSettings.announcement,
                        maintenanceMode = mergedSettings.maintenanceMode,
                        planPrices = mergedSettings.planPrices,
                        ownerWhatsApp = ownerWhatsApp,
                        ownerEmail = ownerEmail,
                    )
                }
            }
            _appSettings.value = mergedSettings
            val syncResult = syncAppSettingsToCloudWithRetry(mergedSettings)
            _isBusy.value = false
            _adminMessage.value = if (syncResult.isSuccess) {
                localVaultStore.setUpdatePopupSyncPending(false)
                _unsyncedUpdatePopup.value = false
                "Updated NET FAST application settings across all devices."
            } else {
                val reason = syncResult.exceptionOrNull()?.localizedMessage ?: "offline"
                "Settings updated locally ($reason). Check internet and retry."
            }
        }
    }

    fun logoutAdmin() {
        _sessionToken.value = null
        _lastGeneratedKey.value = null
    }

    fun clearMessage() {
        _adminMessage.value = null
    }
}
