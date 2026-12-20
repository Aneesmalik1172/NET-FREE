package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.AdminAuditLog
import com.example.model.AppSettingsModel
import com.example.model.BonusPlatform
import com.example.model.BonusTaskItem
import com.example.model.BuiltInPackageKey
import com.example.model.DashboardStatistics
import com.example.model.GameRouteItem
import com.example.model.SubscriptionPlan
import com.example.model.UserProfile
import com.example.ui.components.AppUpdatePopupDialog
import com.example.ui.components.GlassNavyCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryTile
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNetFastColors
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    statistics: DashboardStatistics,
    users: List<UserProfile>,
    userSearchQuery: String,
    builtInPackageKeys: List<BuiltInPackageKey> = emptyList(),
    bonusTasks: List<BonusTaskItem> = emptyList(),
    adminGames: List<GameRouteItem> = emptyList(),
    auditLogs: List<AdminAuditLog>,
    appSettings: AppSettingsModel,
    isBusy: Boolean,
    adminMessage: String?,
    onSearchUsersChange: (String) -> Unit,
    onSaveBonusTask: (BonusPlatform, String, String, String, Int) -> Unit = { _, _, _, _, _ -> },
    onDeleteBonusTask: (String) -> Unit = {},
    onSaveAdminGame: (String, String, Int, String) -> Unit = { _, _, _, _ -> },
    onDeleteAdminGame: (String) -> Unit = {},
    onSaveUpdatePopup: (Boolean, String, String) -> Unit = { _, _, _ -> },
    onActivateDirect: (String, SubscriptionPlan) -> Unit,
    onExtendUser: (String, SubscriptionPlan) -> Unit,
    onRevokeUser: (String) -> Unit,
    onSaveAppSettings: (AppSettingsModel, String?, String?) -> Unit,
    onChangeAdminPassword: (String, String) -> Unit = { _, _ -> },
    onLogout: () -> Unit,
) {
    val ext = LocalNetFastColors.current
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Users", "Keys", "Bonus", "Games", "Updates", "Settings")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("NET FAST Admin Panel", style = MaterialTheme.typography.headlineMedium) },
                actions = {
                    IconButton(onClick = onLogout) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Logout Admin")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 720.dp),
        ) {
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 8.dp,
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, style = MaterialTheme.typography.labelLarge) },
                        modifier = Modifier.testTag("admin_tab_${title.lowercase()}"),
                    )
                }
            }

            if (!adminMessage.isNullOrBlank()) {
                Surface(
                    color = ext.accentBlue.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ext.accentBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        text = adminMessage,
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            when (selectedTab) {
                0 -> AdminOverviewTab(statistics, auditLogs)
                1 -> AdminUsersTab(
                    users = users,
                    searchQuery = userSearchQuery,
                    isBusy = isBusy,
                    onSearchChange = onSearchUsersChange,
                    onActivateDirect = onActivateDirect,
                    onExtendUser = onExtendUser,
                    onRevokeUser = onRevokeUser,
                )
                2 -> AdminKeysTab(
                    builtInPackageKeys = builtInPackageKeys,
                    appSettings = appSettings,
                    onCopyKey = { copyToClipboard(context, "NET FAST Key", it) },
                    onShareKey = { pkgName, raw ->
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "NET FAST Premium ($pkgName) Activation Key: $raw")
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Activation Key"))
                    },
                )
                3 -> AdminBonusTab(
                    bonusTasks = bonusTasks,
                    isBusy = isBusy,
                    onSaveBonusTask = onSaveBonusTask,
                    onDeleteBonusTask = onDeleteBonusTask,
                )
                4 -> AdminGamesTab(
                    adminGames = adminGames,
                    isBusy = isBusy,
                    onSaveAdminGame = onSaveAdminGame,
                    onDeleteAdminGame = onDeleteAdminGame,
                )
                5 -> AdminUpdatesTab(
                    appSettings = appSettings,
                    isBusy = isBusy,
                    onSaveUpdatePopup = onSaveUpdatePopup,
                )
                6 -> AdminSettingsTab(
                    appSettings = appSettings,
                    isBusy = isBusy,
                    onSave = onSaveAppSettings,
                    onChangePassword = onChangeAdminPassword,
                )
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(
    stats: DashboardStatistics,
    auditLogs: List<AdminAuditLog>,
) {
    val ext = LocalNetFastColors.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("PLATFORM METRICS", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TelemetryTile("TOTAL USERS", stats.totalUsers.toString(), ext.accentBlue, modifier = Modifier.weight(1f))
                TelemetryTile("PREMIUM USERS", stats.premiumUsers.toString(), ext.success, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TelemetryTile("FREE USERS", stats.freeUsers.toString(), ext.accentCyan, modifier = Modifier.weight(1f))
                TelemetryTile("EXPIRED", stats.expiredSubscriptions.toString(), ext.warning, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TelemetryTile("ACTIVE KEYS", stats.activeKeys.toString(), ext.accentBlue, modifier = Modifier.weight(1f))
                TelemetryTile("REDEEMED KEYS", stats.redeemedKeys.toString(), ext.success, modifier = Modifier.weight(1f))
            }
        }
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text("RECENT ADMIN AUDIT LOGS", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
        }
        if (auditLogs.isEmpty()) {
            item {
                Text("No audit log entries yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(auditLogs) { log ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = ext.cardBackground,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("${log.action} • ${log.targetId}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(log.details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUsersTab(
    users: List<UserProfile>,
    searchQuery: String,
    isBusy: Boolean,
    onSearchChange: (String) -> Unit,
    onActivateDirect: (String, SubscriptionPlan) -> Unit,
    onExtendUser: (String, SubscriptionPlan) -> Unit,
    onRevokeUser: (String) -> Unit,
) {
    val ext = LocalNetFastColors.current
    var directUserId by remember { mutableStateOf("") }
    var directPlan by remember { mutableStateOf(SubscriptionPlan.THREE_WEEKS) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassNavyCard(highlightBorder = true) {
                Text("DIRECT PREMIUM ACTIVATION", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = directUserId,
                    onValueChange = { directUserId = it.uppercase() },
                    label = { Text("Target User ID (NETFAST-XXXXXXXXXXXX)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_direct_user_id"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                PlanChipsRow(selected = directPlan, onSelect = { directPlan = it })
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onActivateDirect(directUserId, directPlan) },
                    enabled = !isBusy && directUserId.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_direct_activate_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                ) {
                    Text("ACTIVATE PREMIUM", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                label = { Text("Search by User ID") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_user_search_input"),
            )
        }

        items(users) { user ->
            GlassNavyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user.userId,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            fontWeight = FontWeight.Bold,
                        )
                        val exp = user.subscriptionExpiry?.toDate()?.let {
                            SimpleDateFormat("MMM dd, yyyy", Locale.US).format(it)
                        } ?: "None"
                        Text("Plan: ${user.resolvedPlan.displayName} • Expiry: $exp", style = MaterialTheme.typography.bodyMedium)
                    }
                    StatusPill(
                        text = if (user.isCurrentlyPremium) "PREMIUM" else user.premiumStatus,
                        color = if (user.isCurrentlyPremium) ext.success else ext.accentBlue,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onExtendUser(user.userId, SubscriptionPlan.ONE_WEEK) }) {
                        Text("+1 Week")
                    }
                    OutlinedButton(onClick = { onRevokeUser(user.userId) }) {
                        Text("Revoke", color = ext.danger)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminKeysTab(
    builtInPackageKeys: List<BuiltInPackageKey>,
    appSettings: AppSettingsModel,
    onCopyKey: (String) -> Unit,
    onShareKey: (String, String) -> Unit,
) {
    val ext = LocalNetFastColors.current

    LazyColumn(
        modifier = Modifier.testTag("admin_keys_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassNavyCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = null,
                        tint = ext.accentBlue,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "READY-TO-USE PACKAGE KEYS",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.accentBlue,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "All premium package keys are pre-generated and work on every phone with zero sync required. Each user can redeem each key exactly 1 time per device — reusing it shows expired/already redeemed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(builtInPackageKeys, key = { it.plan.code }) { pkgKey ->
            GlassNavyCard(
                highlightBorder = !pkgKey.isRedeemedOnThisDevice,
                modifier = Modifier.testTag("admin_package_key_card_${pkgKey.plan.code}"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${pkgKey.plan.displayName} Pass (${pkgKey.durationDays} Days)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Price: ${appSettings.priceFor(pkgKey.plan)} • Works on all phones (1x/device)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusPill(
                        text = if (pkgKey.isRedeemedOnThisDevice) "USED HERE" else "1x / DEVICE",
                        color = if (pkgKey.isRedeemedOnThisDevice) ext.warning else ext.success,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = ext.accentBlue.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, ext.accentBlue.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = pkgKey.rawKey,
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        fontWeight = FontWeight.Bold,
                        color = ext.accentBlue,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("admin_package_key_value_${pkgKey.plan.code}"),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { onCopyKey(pkgKey.rawKey) },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_copy_key_${pkgKey.plan.code}"),
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Key", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onShareKey(pkgKey.plan.displayName, pkgKey.rawKey) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_share_key_${pkgKey.plan.code}"),
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminBonusTab(
    bonusTasks: List<BonusTaskItem>,
    isBusy: Boolean,
    onSaveBonusTask: (BonusPlatform, String, String, String, Int) -> Unit,
    onDeleteBonusTask: (String) -> Unit,
) {
    val ext = LocalNetFastColors.current
    var selectedPlatform by remember { mutableStateOf(BonusPlatform.YOUTUBE) }
    var taskTitle by remember { mutableStateOf(BonusPlatform.YOUTUBE.defaultTaskTitle) }
    var taskUrl by remember { mutableStateOf("") }
    var rewardKey by remember { mutableStateOf("") }
    var durationDaysText by remember { mutableStateOf("1") }

    LazyColumn(
        modifier = Modifier.testTag("admin_bonus_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassNavyCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = ext.accentBlue, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ADD BONUS TASK", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "YouTube (2d), Telegram (2d), WhatsApp (1d), and Website (1d) are preloaded automatically. Add extra bonus tasks below anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BonusPlatform.entries.chunked(3).forEach { chunk ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            chunk.forEach { platform ->
                                FilterChip(
                                    selected = selectedPlatform == platform,
                                    onClick = {
                                        val prevDefault = selectedPlatform.defaultTaskTitle
                                        selectedPlatform = platform
                                        if (taskTitle.isBlank() || taskTitle == prevDefault) {
                                            taskTitle = platform.defaultTaskTitle
                                        }
                                    },
                                    label = { Text(platform.displayName) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_bonus_platform_${platform.code}"),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = taskTitle,
                    onValueChange = { taskTitle = it },
                    label = { Text("Task Title Shown to Users (English)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_bonus_title_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = taskUrl,
                    onValueChange = { taskUrl = it },
                    label = { Text("Channel / Page / Group Link (YouTube, FB, TikTok, IG, WA)") },
                    leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_bonus_link_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = rewardKey,
                    onValueChange = { rewardKey = it.uppercase() },
                    label = { Text("Bonus Reward Key (e.g. NF-BNXX-1DAY-...)") },
                    leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_bonus_key_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = durationDaysText,
                    onValueChange = { v -> durationDaysText = v.filter { it.isDigit() }.take(4) },
                    label = { Text("Free Premium Duration (Days)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_bonus_days_input"),
                )
                Spacer(modifier = Modifier.height(12.dp))
                val parsedDays = durationDaysText.toIntOrNull()?.coerceIn(1, 3650) ?: 1
                Button(
                    onClick = {
                        onSaveBonusTask(selectedPlatform, taskTitle, taskUrl, rewardKey, parsedDays)
                        taskUrl = ""
                        rewardKey = ""
                    },
                    enabled = !isBusy && taskUrl.isNotBlank() && rewardKey.trim().length >= 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_bonus_save_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                ) {
                    Text(
                        text = if (isBusy) "SAVING..." else "SAVE BONUS TASK",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        item {
            Text(
                text = "ACTIVE BONUS TASKS (${bonusTasks.size})",
                style = MaterialTheme.typography.labelLarge,
                color = ext.accentBlue,
            )
        }

        if (bonusTasks.isEmpty()) {
            item {
                Text(
                    text = "No bonus tasks configured.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(bonusTasks, key = { it.id }) { task ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = ext.cardBackground,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${task.resolvedPlatform.displayName} • ${task.title}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = task.url,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.accentBlue,
                            )
                            Text(
                                text = "Key: ${task.rewardKey} (${task.durationDays}d) • ACTIVE",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = ext.success,
                            )
                        }
                        IconButton(
                            onClick = { onDeleteBonusTask(task.id) },
                            modifier = Modifier.testTag("admin_bonus_delete_${task.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete bonus task",
                                tint = ext.danger,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminGamesTab(
    adminGames: List<GameRouteItem>,
    isBusy: Boolean,
    onSaveAdminGame: (String, String, Int, String) -> Unit,
    onDeleteAdminGame: (String) -> Unit,
) {
    val ext = LocalNetFastColors.current
    var gameTitle by remember { mutableStateOf("") }
    var probeHost by remember { mutableStateOf("1.1.1.1") }
    var probePortText by remember { mutableStateOf("443") }
    var tip by remember { mutableStateOf("") }

    val quickPresets = listOf(
        Triple("Valorant Mobile", "1.1.1.1", "Use 5 GHz Wi-Fi & Singapore/ME DNS route"),
        Triple("Mobile Legends", "8.8.8.8", "Lock 4G/5G and run DNS Optimize before ranked"),
        Triple("Apex Legends Mobile", "1.0.0.1", "Disable background sync during matches"),
        Triple("Genshin Impact", "9.9.9.9", "Prefer low-jitter fiber or 5 GHz Wi-Fi"),
    )

    LazyColumn(
        modifier = Modifier.testTag("admin_games_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassNavyCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = ext.accentBlue, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("PUBLISH GAME PROFILE", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Add new online games for all users. Published games appear automatically in everyone's Gaming Mode selector alongside PUBG Mobile.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickPresets.chunked(2).forEach { chunk ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            chunk.forEach { (presetTitle, presetHost, presetTip) ->
                                FilterChip(
                                    selected = gameTitle == presetTitle,
                                    onClick = {
                                        gameTitle = presetTitle
                                        probeHost = presetHost
                                        probePortText = "443"
                                        tip = presetTip
                                    },
                                    label = { Text(presetTitle, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = gameTitle,
                    onValueChange = { gameTitle = it },
                    label = { Text("Game Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_game_title_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = probeHost,
                        onValueChange = { probeHost = it },
                        label = { Text("Probe Host / IP") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        modifier = Modifier
                            .weight(1.7f)
                            .testTag("admin_game_host_input"),
                    )
                    OutlinedTextField(
                        value = probePortText,
                        onValueChange = { v -> probePortText = v.filter { it.isDigit() }.take(5) },
                        label = { Text("Port") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_game_port_input"),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = tip,
                    onValueChange = { tip = it },
                    label = { Text("Connectivity Tip (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_game_tip_input"),
                )
                Spacer(modifier = Modifier.height(12.dp))
                val port = probePortText.toIntOrNull()?.coerceIn(1, 65535) ?: 443
                Button(
                    onClick = {
                        onSaveAdminGame(gameTitle, probeHost, port, tip)
                        gameTitle = ""
                        tip = ""
                    },
                    enabled = !isBusy && gameTitle.trim().length >= 2 && probeHost.trim().length >= 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_game_save_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                ) {
                    Text(
                        text = if (isBusy) "PUBLISHING..." else "PUBLISH GAME TO ALL USERS",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        item {
            Text(
                text = "PUBLISHED ADMIN GAMES (${adminGames.size})",
                style = MaterialTheme.typography.labelLarge,
                color = ext.accentBlue,
            )
        }

        if (adminGames.isEmpty()) {
            item {
                Text(
                    text = "No extra admin games published yet. Built-in games remain available to all users.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(adminGames, key = { it.id }) { game ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = ext.cardBackground,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = game.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${game.probeHost}:${game.probePort}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = ext.accentBlue,
                            )
                            if (game.tip.isNotBlank()) {
                                Text(
                                    text = game.tip,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(
                            onClick = { onDeleteAdminGame(game.id) },
                            modifier = Modifier.testTag("admin_game_delete_${game.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete published game",
                                tint = ext.danger,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUpdatesTab(
    appSettings: AppSettingsModel,
    isBusy: Boolean,
    onSaveUpdatePopup: (Boolean, String, String) -> Unit,
) {
    val ext = LocalNetFastColors.current
    var popupEnabled by remember(appSettings.updatePopupUpdatedAtMs, appSettings.updatePopupEnabled) {
        mutableStateOf(appSettings.updatePopupEnabled)
    }
    var updateMessage by remember(appSettings.updatePopupUpdatedAtMs, appSettings.updatePopupMessage) {
        mutableStateOf(appSettings.updatePopupMessage)
    }
    var updateUrl by remember(appSettings.updatePopupUpdatedAtMs, appSettings.updatePopupUrl) {
        mutableStateOf(appSettings.updatePopupUrl)
    }
    var showPreviewDialog by remember { mutableStateOf(false) }

    val statusText = if (appSettings.hasActiveUpdatePopup) "POPUP ACTIVE" else "POPUP OFF"
    val statusColor = if (appSettings.hasActiveUpdatePopup) ext.success else MaterialTheme.colorScheme.onSurfaceVariant

    if (showPreviewDialog) {
        AppUpdatePopupDialog(
            message = updateMessage.ifBlank { "Write your update message to preview how users will see it." },
            updateUrl = updateUrl,
            onLater = { showPreviewDialog = false },
            onLinkUnavailable = { showPreviewDialog = false },
        )
    }

    LazyColumn(
        modifier = Modifier.testTag("admin_updates_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassNavyCard(highlightBorder = appSettings.hasActiveUpdatePopup) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdateAlt,
                            contentDescription = null,
                            tint = ext.accentBlue,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "APP UPDATE POPUP",
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.accentBlue,
                        )
                    }
                    StatusPill(text = statusText, color = statusColor)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Configure an update popup that appears on every app open. Only your message is shown — the link stays hidden inside the Update button.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            GlassNavyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show Popup on App Open",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (popupEnabled) "Users will see this popup on every launch." else "Popup is hidden from users.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = popupEnabled,
                        onCheckedChange = { popupEnabled = it },
                        modifier = Modifier.testTag("admin_update_popup_toggle"),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = updateMessage,
                    onValueChange = { updateMessage = it.take(1200) },
                    label = { Text("Update Message (shown to all users)") },
                    placeholder = { Text("e.g. New version available! Faster connection, lower ping & bug fixes.") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_update_message_input"),
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = updateUrl,
                    onValueChange = { updateUrl = it.take(600) },
                    label = { Text("Update Link (hidden inside Update button)") },
                    placeholder = { Text("https://example.com/netfast-latest.apk") },
                    leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_update_url_input"),
                )

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Only your message text is visible to users. The raw link opens silently when they tap Update.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(14.dp))

                val canSave = !isBusy && (!popupEnabled || (updateMessage.isNotBlank() && updateUrl.isNotBlank()))
                Button(
                    onClick = { onSaveUpdatePopup(popupEnabled, updateMessage, updateUrl) },
                    enabled = canSave,
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_save_update_popup_button"),
                ) {
                    Text(
                        text = if (isBusy) "BROADCASTING..." else if (popupEnabled) "SAVE & BROADCAST UPDATE" else "SAVE (POPUP OFF)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { showPreviewDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_preview_update_popup_button"),
                    ) {
                        Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview Popup")
                    }

                    OutlinedButton(
                        onClick = {
                            popupEnabled = false
                            onSaveUpdatePopup(false, updateMessage, updateUrl)
                        },
                        enabled = !isBusy && (appSettings.updatePopupEnabled || popupEnabled),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_disable_update_popup_button"),
                    ) {
                        Text("Turn Off")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSettingsTab(
    appSettings: AppSettingsModel,
    isBusy: Boolean,
    onSave: (AppSettingsModel, String?, String?) -> Unit,
    onChangePassword: (String, String) -> Unit,
) {
    val ext = LocalNetFastColors.current
    var ownerName by remember(appSettings) { mutableStateOf(appSettings.ownerName) }
    var ownerTitle by remember(appSettings) { mutableStateOf(appSettings.ownerTitle) }
    var announcement by remember(appSettings) { mutableStateOf(appSettings.announcement) }
    var maintenanceMode by remember(appSettings) { mutableStateOf(appSettings.maintenanceMode) }
    var newWhatsApp by remember { mutableStateOf("") }
    var newEmail by remember { mutableStateOf("") }
    var currentPw by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    val prices = remember(appSettings) {
        mutableStateMapOf<String, String>().apply {
            SubscriptionPlan.purchasablePlans.forEach { plan ->
                put(plan.code, appSettings.priceFor(plan))
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassNavyCard {
                Text("PLAN PRICING", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
                Spacer(modifier = Modifier.height(8.dp))
                SubscriptionPlan.purchasablePlans.forEach { plan ->
                    OutlinedTextField(
                        value = prices[plan.code] ?: plan.defaultPrice,
                        onValueChange = { prices[plan.code] = it },
                        label = { Text("${plan.displayName} Price") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    )
                }
            }
        }

        item {
            GlassNavyCard {
                Text("OWNER & ANNOUNCEMENTS", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("Owner Name") }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = ownerTitle, onValueChange = { ownerTitle = it }, label = { Text("Owner Position") }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = announcement, onValueChange = { announcement = it }, label = { Text("Dashboard Announcement") }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Maintenance Mode")
                    Switch(checked = maintenanceMode, onCheckedChange = { maintenanceMode = it })
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = newWhatsApp,
                    onValueChange = { newWhatsApp = it },
                    label = { Text("Update Owner WhatsApp (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = newEmail,
                    onValueChange = { newEmail = it },
                    label = { Text("Update Owner Email (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        onSave(
                            appSettings.copy(
                                ownerName = ownerName,
                                ownerTitle = ownerTitle,
                                announcement = announcement,
                                maintenanceMode = maintenanceMode,
                                planPrices = prices.toMap(),
                            ),
                            newWhatsApp.takeIf { it.isNotBlank() },
                            newEmail.takeIf { it.isNotBlank() },
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                ) {
                    Text("SAVE APPLICATION SETTINGS", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            GlassNavyCard {
                Text("CHANGE OWNER PASSWORD", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = currentPw,
                    onValueChange = { currentPw = it },
                    label = { Text("Current Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = newPw,
                    onValueChange = { newPw = it },
                    label = { Text("New Password (min 6 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        onChangePassword(currentPw, newPw)
                        currentPw = ""
                        newPw = ""
                    },
                    enabled = !isBusy && currentPw.isNotBlank() && newPw.length >= 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text("UPDATE PASSWORD", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PlanChipsRow(
    selected: SubscriptionPlan,
    onSelect: (SubscriptionPlan) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SubscriptionPlan.purchasablePlans.chunked(3).forEach { chunk ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                chunk.forEach { plan ->
                    FilterChip(
                        selected = selected == plan,
                        onClick = { onSelect(plan) },
                        label = { Text(plan.displayName) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
