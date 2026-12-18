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

    private val _appSettings = MutableStateFlow(AppSettingsModel())
    val appSettings: StateFlow<AppSettingsModel> = _appSettings.asStateFlow()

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
            repo.observeBonusTasks()
                .catch { handleStreamError(it) }
                .collect { remoteTasks ->
                    val merged = (remoteTasks + localVaultStore.loadBonusTasks())
                        .distinctBy { it.id.ifBlank { "${it.platform}_${it.url}_${it.rewardKey}" } }
                    localVaultStore.saveBonusTasks(merged)
                    _bonusTasks.value = merged
                }
        }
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
            repo.observeAppSettings()
                .catch { handleStreamError(it) }
                .collect { _appSettings.value = it }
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
            var cloudSyncNote = ""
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
                val syncResult = withTimeoutOrNull(4500L) {
                    repository?.saveGeneratedKeyDirect(record)
                }
                if (syncResult?.isFailure == true) {
                    cloudSyncNote = " (Saved locally; cloud sync pending)"
                }
            } else {
                _lastGeneratedKey.value = generated
            }
            _isBusy.value = false
            _adminMessage.value = "Generated 1-time ${plan.displayName} key$cloudSyncNote. Copy or share it now."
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
            var cloudSyncNote = ""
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
                val syncResult = withTimeoutOrNull(4500L) {
                    repository?.saveGeneratedKeyDirect(record)
                }
                if (syncResult?.isFailure == true) {
                    cloudSyncNote = " (Saved locally; cloud sync pending)"
                }
            } else {
                _lastGeneratedKey.value = generated
            }
            _isBusy.value = false
            val label = if (days == 1) "1 Day" else "$days Days"
            _adminMessage.value = "Generated Shared ($label) key$cloudSyncNote — every User ID can redeem this key 1 time."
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
        val trimmedKey = rewardKey.trim().uppercase()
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
        val safeTitle = title.trim().ifBlank { platform.defaultTaskTitle }
        val safeDays = (localVaultStore.findLocalKeyDuration(trimmedKey) ?: durationDays).coerceIn(1, 3650)
        val taskId = "bonus_${System.currentTimeMillis()}"
        val task = BonusTaskItem(
            id = taskId,
            platform = platform.code,
            title = safeTitle,
            url = normalizedUrl,
            rewardKey = trimmedKey,
            durationDays = safeDays,
            active = true,
            createdAt = Timestamp(Date()),
        )

        viewModelScope.launch {
            _isBusy.value = true
            _bonusTasks.value = localVaultStore.addOrUpdateBonusTask(task)
            repository?.saveBonusTask(task)
            _isBusy.value = false
            _adminMessage.value = "Bonus task saved! All users can now view it in the Bonus section."
        }
    }

    fun deleteBonusTask(taskId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _bonusTasks.value = localVaultStore.deleteBonusTask(taskId)
            repository?.deleteBonusTask(taskId)
            _isBusy.value = false
            _adminMessage.value = "Bonus task deleted."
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

    fun saveAppSettings(
        settings: AppSettingsModel,
        ownerWhatsApp: String? = null,
        ownerEmail: String? = null,
    ) {
        val token = _sessionToken.value ?: "local_owner_session"
        viewModelScope.launch {
            _isBusy.value = true
            if (token != "local_owner_session" && backendApiClient?.isConfigured() == true) {
                withTimeoutOrNull(4500L) {
                    backendApiClient.updateAppSettings(
                        sessionToken = token,
                        ownerName = settings.ownerName,
                        ownerTitle = settings.ownerTitle,
                        announcement = settings.announcement,
                        maintenanceMode = settings.maintenanceMode,
                        planPrices = settings.planPrices,
                        ownerWhatsApp = ownerWhatsApp,
                        ownerEmail = ownerEmail,
                    )
                }
            }
            withTimeoutOrNull(4500L) { repository?.adminSaveAppSettingsDirect(settings) }
            _appSettings.value = settings
            _isBusy.value = false
            _adminMessage.value = "Updated NET FAST application settings."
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
