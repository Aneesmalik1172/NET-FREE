package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackendApiClient
import com.example.data.GeneratedKeyResult
import com.example.data.NetFastRepository
import com.example.model.AdminAuditLog
import com.example.model.AppSettingsModel
import com.example.model.DashboardStatistics
import com.example.model.PremiumKeyRecord
import com.example.model.SubscriptionPlan
import com.example.model.UserProfile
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

class AdminViewModel(
    private val repository: NetFastRepository,
    private val backendApiClient: BackendApiClient,
) : ViewModel() {

    private val _sessionToken = MutableStateFlow<String?>(null)
    val sessionToken: StateFlow<String?> = _sessionToken.asStateFlow()

    private val _mustChangeInitialPassword = MutableStateFlow(false)
    val mustChangeInitialPassword: StateFlow<Boolean> = _mustChangeInitialPassword.asStateFlow()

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

    private val _keys = MutableStateFlow<List<PremiumKeyRecord>>(emptyList())
    val keys: StateFlow<List<PremiumKeyRecord>> = _keys.asStateFlow()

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
            activeKeys = keys.count { it.status == "UNUSED" },
            redeemedKeys = keys.count { it.status == "REDEEMED" },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardStatistics())

    fun loginWithBackend(password: String) {
        if (password.isBlank()) {
            _adminMessage.value = "Enter your owner admin password."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = backendApiClient.adminLogin(password)
            _isBusy.value = false
            res.onSuccess { login ->
                _sessionToken.value = login.sessionToken
                _mustChangeInitialPassword.value = login.mustChangeInitialPassword
                startAdminListeners()
            }.onFailure { err ->
                _adminMessage.value = err.localizedMessage ?: "Admin authentication failed."
            }
        }
    }

    fun setupInitialPassword(newPassword: String) {
        if (newPassword.length < 10) {
            _adminMessage.value = "Admin password must be at least 10 characters."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = backendApiClient.adminSetupInitialPassword(newPassword)
            _isBusy.value = false
            res.onSuccess {
                _adminMessage.value = "Initial admin password saved. Sign in with your new password."
            }.onFailure { err ->
                _adminMessage.value = err.localizedMessage ?: "Initial setup failed."
            }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String) {
        val token = _sessionToken.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = backendApiClient.adminChangePassword(token, currentPassword, newPassword)
            _isBusy.value = false
            res.onSuccess {
                _mustChangeInitialPassword.value = false
                _adminMessage.value = "Admin password updated successfully."
            }.onFailure { err ->
                _adminMessage.value = err.localizedMessage ?: "Password update failed."
            }
        }
    }

    private fun startAdminListeners() {
        viewModelScope.launch {
            repository.observeAllUsersForAdmin()
                .catch { handleStreamError(it) }
                .collect { _users.value = it }
        }
        viewModelScope.launch {
            repository.observePremiumKeysForAdmin()
                .catch { handleStreamError(it) }
                .collect { _keys.value = it }
        }
        viewModelScope.launch {
            repository.observeAuditLogsForAdmin()
                .catch { handleStreamError(it) }
                .collect { _auditLogs.value = it }
        }
        viewModelScope.launch {
            repository.observeAppSettings()
                .catch { handleStreamError(it) }
                .collect { _appSettings.value = it }
        }
    }

    private fun handleStreamError(error: Throwable) {
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        _adminMessage.value = (fsErr ?: error).message ?: "Admin data sync error"
    }

    fun setUserSearchQuery(query: String) {
        _userSearchQuery.value = query
    }

    fun generateKey(plan: SubscriptionPlan) {
        val token = _sessionToken.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = backendApiClient.generatePremiumKey(token, plan.code)
            _isBusy.value = false
            res.onSuccess { generated ->
                _lastGeneratedKey.value = generated
                _adminMessage.value = "Generated 1-time ${plan.displayName} key. Copy or share it now — plaintext keys are shown only once."
            }.onFailure { err ->
                _adminMessage.value = err.localizedMessage ?: "Key generation failed."
            }
        }
    }

    fun generateCustomDaysKey(days: Int) {
        val token = _sessionToken.value ?: return
        if (days !in 1..3650) {
            _adminMessage.value = "Enter custom days between 1 and 3650."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = backendApiClient.generatePremiumKey(token, SubscriptionPlan.CUSTOM.code, customDays = days)
            _isBusy.value = false
            res.onSuccess { generated ->
                _lastGeneratedKey.value = generated
                val label = if (days == 1) "1 Day" else "$days Days"
                _adminMessage.value = "Generated 1-time Custom ($label) key. Copy or share it now — plaintext keys are shown only once."
            }.onFailure { err ->
                _adminMessage.value = err.localizedMessage ?: "Custom key generation failed."
            }
        }
    }

    fun clearLastGeneratedKey() {
        _lastGeneratedKey.value = null
    }

    fun activatePremiumDirectly(targetUserId: String, plan: SubscriptionPlan) {
        val token = _sessionToken.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = backendApiClient.activatePremiumDirectly(token, targetUserId.trim().uppercase(), plan.code)
            _isBusy.value = false
            res.onSuccess {
                _adminMessage.value = "Activated ${plan.displayName} for $targetUserId."
            }.onFailure { err ->
                _adminMessage.value = err.localizedMessage ?: "Direct activation failed."
            }
        }
    }

    fun extendPremium(targetUserId: String, plan: SubscriptionPlan) {
        val token = _sessionToken.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = backendApiClient.extendPremium(token, targetUserId.trim().uppercase(), plan.code)
            _isBusy.value = false
            res.onSuccess {
                _adminMessage.value = "Extended $targetUserId by ${plan.displayName}."
            }.onFailure { err ->
                _adminMessage.value = err.localizedMessage ?: "Extension failed."
            }
        }
    }

    fun revokePremium(targetUserId: String) {
        val token = _sessionToken.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = backendApiClient.revokePremium(token, targetUserId.trim().uppercase())
            _isBusy.value = false
            res.onSuccess {
                _adminMessage.value = "Revoked Premium for $targetUserId."
            }.onFailure { err ->
                _adminMessage.value = err.localizedMessage ?: "Revocation failed."
            }
        }
    }

    fun saveAppSettings(
        settings: AppSettingsModel,
        ownerWhatsApp: String? = null,
        ownerEmail: String? = null,
    ) {
        val token = _sessionToken.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val apiRes = backendApiClient.updateAppSettings(
                sessionToken = token,
                ownerName = settings.ownerName,
                ownerTitle = settings.ownerTitle,
                announcement = settings.announcement,
                maintenanceMode = settings.maintenanceMode,
                planPrices = settings.planPrices,
                ownerWhatsApp = ownerWhatsApp,
                ownerEmail = ownerEmail,
            )
            val finalRes = if (apiRes.isSuccess) apiRes else repository.adminSaveAppSettingsDirect(settings)
            _isBusy.value = false
            finalRes.onSuccess {
                _adminMessage.value = "Updated NET FAST application settings."
            }.onFailure { err ->
                _adminMessage.value = err.localizedMessage ?: "Failed to update settings."
            }
        }
    }

    fun logoutAdmin() {
        _sessionToken.value = null
        _mustChangeInitialPassword.value = false
        _lastGeneratedKey.value = null
    }

    fun clearMessage() {
        _adminMessage.value = null
    }
}
