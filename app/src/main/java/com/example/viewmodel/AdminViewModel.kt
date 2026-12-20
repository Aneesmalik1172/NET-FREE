package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackendApiClient
import com.example.data.NetFastRepository
import com.example.model.AdminAuditLog
import com.example.model.AppSettingsModel
import com.example.model.BonusPlatform
import com.example.model.BonusTaskItem
import com.example.model.BuiltInPackageKey
import com.example.model.DashboardStatistics
import com.example.model.GameRouteItem
import com.example.model.GameSource
import com.example.model.SubscriptionPlan
import com.example.model.UserProfile
import com.example.security.LocalVaultStore
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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

    private val _userSearchQuery = MutableStateFlow("")
    val userSearchQuery: StateFlow<String> = _userSearchQuery.asStateFlow()

    private val _users = MutableStateFlow<List<UserProfile>>(listOf(localVaultStore.loadUserProfile(currentDeviceUserId)))
    val filteredUsers: StateFlow<List<UserProfile>> = combine(_users, _userSearchQuery) { list, query ->
        val q = query.trim().uppercase()
        if (q.isBlank()) list else list.filter { it.userId.uppercase().contains(q) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), listOf(localVaultStore.loadUserProfile(currentDeviceUserId)))

    private val _builtInPackageKeys = MutableStateFlow<List<BuiltInPackageKey>>(localVaultStore.loadBuiltInPackageKeys())
    val builtInPackageKeys: StateFlow<List<BuiltInPackageKey>> = _builtInPackageKeys.asStateFlow()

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

    val statistics: StateFlow<DashboardStatistics> = combine(_users, _builtInPackageKeys) { users, pkgKeys ->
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
            activeKeys = pkgKeys.count { !it.isRedeemedOnThisDevice },
            redeemedKeys = pkgKeys.count { it.isRedeemedOnThisDevice },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardStatistics())

    fun refreshLocalAdminData() {
        _builtInPackageKeys.value = localVaultStore.loadBuiltInPackageKeys()
        _bonusTasks.value = localVaultStore.loadBonusTasks()
        _adminGames.value = localVaultStore.loadAdminGames()
        _users.value = listOf(localVaultStore.loadUserProfile(currentDeviceUserId))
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

    fun loginWithPassword(password: String) {
        val trimmed = password.trim()
        if (trimmed.isEmpty()) {
            _adminMessage.value = "Enter your owner admin password."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val ok = localVaultStore.verifyAdminPassword(trimmed)
            _isBusy.value = false

            if (ok) {
                _sessionToken.value = "local_owner_session"
                _adminMessage.value = null
                refreshLocalAdminData()
            } else {
                _adminMessage.value = "Incorrect owner admin password."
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
        localVaultStore.updateAdminPassword(newPassword.trim())
        _adminMessage.value = "Admin password updated successfully."
    }

    fun setUserSearchQuery(query: String) {
        _userSearchQuery.value = query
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
            _adminMessage.value = "Enter a valid link for the bonus task."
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
        val task = BonusTaskItem(
            id = "bonus_${System.currentTimeMillis()}",
            platform = platform.code,
            title = safeTitle,
            url = normalizedUrl.take(500),
            rewardKey = trimmedKey.take(64),
            durationDays = safeDays,
            active = true,
            createdAt = Timestamp(Date()),
        )
        _bonusTasks.value = localVaultStore.addOrUpdateBonusTask(task)
        _adminMessage.value = "Bonus task saved and added to Bonus tab!"
    }

    fun deleteBonusTask(taskId: String) {
        _bonusTasks.value = localVaultStore.deleteBonusTask(taskId)
        _adminMessage.value = "Bonus task removed."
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
        _adminGames.value = localVaultStore.addOrUpdateAdminGame(game)
        _adminMessage.value = "Added '${game.title}' to the Gaming tab!"
    }

    fun deleteAdminGame(gameId: String) {
        _adminGames.value = localVaultStore.deleteAdminGame(gameId)
        _adminMessage.value = "Game removed."
    }

    fun activatePremiumDirectly(targetUserId: String, plan: SubscriptionPlan) {
        val cleanedId = targetUserId.trim().uppercase()
        if (cleanedId == currentDeviceUserId) {
            val updated = localVaultStore.activateSubscription(
                guestUserId = cleanedId,
                planCode = plan.code,
                durationDays = plan.durationDays,
                action = "ADMIN_ACTIVATED",
                note = "Direct activation by Owner",
            )
            _users.value = listOf(updated)
            _adminMessage.value = "Activated ${plan.displayName} for $cleanedId."
        } else {
            _adminMessage.value = "Share the pre-generated ${plan.displayName} key from the Keys tab for $cleanedId."
        }
    }

    fun extendPremium(targetUserId: String, plan: SubscriptionPlan) {
        val cleanedId = targetUserId.trim().uppercase()
        if (cleanedId == currentDeviceUserId) {
            val updated = localVaultStore.activateSubscription(
                guestUserId = cleanedId,
                planCode = plan.code,
                durationDays = plan.durationDays,
                action = "ADMIN_EXTENDED",
                note = "Extended by ${plan.displayName}",
            )
            _users.value = listOf(updated)
            _adminMessage.value = "Extended $cleanedId by ${plan.displayName}."
        } else {
            _adminMessage.value = "Share the pre-generated ${plan.displayName} key from the Keys tab for $cleanedId."
        }
    }

    fun revokePremium(targetUserId: String) {
        val cleanedId = targetUserId.trim().uppercase()
        if (cleanedId == currentDeviceUserId) {
            val updated = localVaultStore.revokeSubscription(cleanedId)
            _users.value = listOf(updated)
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
        localVaultStore.saveUpdatePopupCache(
            enabled = enabled,
            message = safeMessage,
            url = normalizedUrl,
            updatedAtMs = timestampMs,
        )
        localVaultStore.setUpdatePopupSyncPending(false)
        _appSettings.value = _appSettings.value.copy(
            updatePopupEnabled = enabled,
            updatePopupMessage = safeMessage,
            updatePopupUrl = normalizedUrl,
            updatePopupUpdatedAtMs = timestampMs,
        )
        _adminMessage.value = if (enabled) {
            "Update popup enabled! It will appear on every app launch."
        } else {
            "Update popup turned OFF."
        }
    }

    fun saveAppSettings(
        settings: AppSettingsModel,
        ownerWhatsApp: String? = null,
        ownerEmail: String? = null,
    ) {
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
        _appSettings.value = mergedSettings
        _adminMessage.value = "Updated NET FAST application settings."
    }

    fun logoutAdmin() {
        _sessionToken.value = null
    }

    fun clearMessage() {
        _adminMessage.value = null
    }
}
