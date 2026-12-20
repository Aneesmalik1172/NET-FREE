package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DnsPreset
import com.example.model.UserProfile
import com.example.security.UserAppPreferences
import com.example.ui.components.AppUpdateGuideDialog
import com.example.ui.components.GlassNavyCard
import com.example.ui.components.PremiumLiveTimerCard
import com.example.ui.components.PremiumTimerButton
import com.example.ui.components.PremiumTimerDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.UserIdCopyCard
import com.example.ui.theme.LocalNetFastColors
import java.util.Locale

@Composable
fun SettingsScreen(
    userProfile: UserProfile,
    preferences: UserAppPreferences,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetBackgroundMonitoring: (Boolean) -> Unit,
    onSetAutoDnsBenchmark: (Boolean) -> Unit,
    onSetStabilityAlerts: (Boolean) -> Unit,
    onSetVoiceGuidance: (Boolean) -> Unit = {},
    onSetDnsPreset: (DnsPreset) -> Unit,
    onSetCustomDns: (String, String) -> Unit,
    onNavigateToUserManual: () -> Unit = {},
    onNavigateToAbout: () -> Unit,
    onOpenAdminLogin: () -> Unit,
    onUserIdCopied: () -> Unit,
    onNavigateToBonus: () -> Unit = {},
    onNavigateToPremium: () -> Unit = {},
    onSpeakGuide: (String, Locale) -> Unit = { _, _ -> },
    onStopVoice: () -> Unit = {},
    onLinkUnavailable: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val ext = LocalNetFastColors.current
    val context = LocalContext.current

    var showDnsDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var showUpdateGuideDialog by remember { mutableStateOf(false) }
    var showLegalDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    // Hidden Triple-Tap Lock (opens Owner Admin Login — never authenticates directly)
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 640.dp)
            .testTag("settings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(text = "Settings", style = MaterialTheme.typography.headlineLarge)
        }

        // Account & User ID Block
        item {
            GlassNavyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("ACCOUNT & USER ID", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PremiumTimerButton(
                            userProfile = userProfile,
                            onClick = { showTimerDialog = true },
                            testTag = "settings_timer_button",
                        )
                        StatusPill(
                            text = if (userProfile.isCurrentlyPremium) "PRO" else "FREE",
                            color = if (userProfile.isCurrentlyPremium) ext.success else ext.accentBlue,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                PremiumLiveTimerCard(
                    userProfile = userProfile,
                    onOpenDetails = { showTimerDialog = true },
                    testTag = "settings_live_timer_card",
                )
                Spacer(modifier = Modifier.height(10.dp))
                UserIdCopyCard(userId = userProfile.userId, onCopied = onUserIdCopied)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Your unique NET FAST User ID is saved securely on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Appearance & Theme Toggle (Light Default vs Dark Navy)
        item {
            GlassNavyCard {
                Text("APPEARANCE & PREFERENCES", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
                Spacer(modifier = Modifier.height(8.dp))

                SettingsSwitchRow(
                    icon = Icons.Filled.DarkMode,
                    title = "Dark Navy Theme",
                    subtitle = if (preferences.darkTheme) "Dark Navy active (toggle off for White)" else "White Theme active (default)",
                    checked = preferences.darkTheme,
                    onCheckedChange = onSetDarkTheme,
                    switchTestTag = "settings_theme_switch",
                )
                SettingsSwitchRow(
                    icon = Icons.Filled.Notifications,
                    title = "Monitoring Notifications",
                    subtitle = "Show live Ping & Stability status while monitoring",
                    checked = preferences.notificationsEnabled,
                    onCheckedChange = onSetNotifications,
                )
                SettingsSwitchRow(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    title = "Voice Guidance",
                    subtitle = "Spoken alerts for optimization, speed tests & boost reports",
                    checked = preferences.voiceGuidanceEnabled,
                    onCheckedChange = onSetVoiceGuidance,
                    switchTestTag = "settings_voice_switch",
                )
                SettingsActionRow(
                    icon = Icons.Filled.Language,
                    title = "Language",
                    subtitle = when (preferences.languageCode) {
                        "ur" -> "Urdu"
                        "ar" -> "Arabic"
                        else -> "English"
                    },
                    onClick = { showLanguageDialog = true },
                )
            }
        }

        // Network Optimizer & DNS Settings
        item {
            GlassNavyCard {
                Text("NETWORK OPTIMIZER & DNS", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
                Spacer(modifier = Modifier.height(8.dp))
                SettingsSwitchRow(
                    icon = Icons.Filled.MonitorHeart,
                    title = "Background Network Monitor",
                    subtitle = "Keep foreground stability monitor active when started",
                    checked = preferences.backgroundMonitoringEnabled,
                    onCheckedChange = onSetBackgroundMonitoring,
                    switchTestTag = "settings_bg_monitor_switch",
                )
                SettingsSwitchRow(
                    icon = Icons.Filled.Bolt,
                    title = "Auto DNS Optimization",
                    subtitle = "Automatically apply fastest benchmarked DNS preset",
                    checked = preferences.autoDnsBenchmark,
                    onCheckedChange = onSetAutoDnsBenchmark,
                    switchTestTag = "settings_auto_dns_switch",
                )
                SettingsSwitchRow(
                    icon = Icons.Filled.Notifications,
                    title = "Stability Alerts",
                    subtitle = "Highlight sudden packet loss or latency spikes",
                    checked = preferences.stabilityAlertsEnabled,
                    onCheckedChange = onSetStabilityAlerts,
                    switchTestTag = "settings_stability_alerts_switch",
                )
                SettingsActionRow(
                    icon = Icons.Filled.Dns,
                    title = "Diagnostic DNS Resolver",
                    subtitle = if (preferences.dnsPreset == DnsPreset.CUSTOM) {
                        "Custom (${preferences.customDnsPrimary} / ${preferences.customDnsSecondary})"
                    } else {
                        preferences.dnsPreset.label
                    },
                    onClick = { showDnsDialog = true },
                )
                SettingsActionRow(
                    icon = Icons.Filled.Settings,
                    title = "System Private DNS",
                    subtitle = "Open Android network settings to configure device Private DNS",
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                        }.onFailure {
                            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                        }
                    },
                )
            }
        }

        // User Manual & Step-by-Step Help (English + Urdu Translation + Voice)
        item {
            GlassNavyCard(highlightBorder = true) {
                Text("USER MANUAL & APP GUIDE", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Complete step-by-step instructions for Optimization, One Tap Boost, Speed/Ping tests, DNS, PUBG Mode, and Premium keys — with instant Urdu translation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onNavigateToUserManual,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_user_manual_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open User Manual (English / اردو)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }

        // App Updates & Bilingual Voice Update Guide
        item {
            GlassNavyCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("APP UPDATES", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
                    StatusPill(text = "EN / اردو", color = ext.success)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "If the app stops working or shows any issue, check for the latest update anytime — includes English & Urdu voice guide.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { showUpdateGuideDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_update_button"),
                ) {
                    Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Update App (Check Latest)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Legal & About
        item {
            GlassNavyCard {
                Text("LEGAL & ABOUT", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
                Spacer(modifier = Modifier.height(8.dp))
                SettingsActionRow(
                    icon = Icons.Filled.Info,
                    title = "About NET FAST",
                    subtitle = "Founder, version & capabilities",
                    onClick = onNavigateToAbout,
                    modifier = Modifier.testTag("settings_about_row"),
                )
                SettingsActionRow(
                    icon = Icons.Filled.Policy,
                    title = "Privacy Policy",
                    subtitle = "Zero browsing logs & local ID handling",
                    onClick = {
                        showLegalDialog = "Privacy Policy" to PRIVACY_SUMMARY
                    },
                )
                SettingsActionRow(
                    icon = Icons.Filled.Policy,
                    title = "Terms and Conditions",
                    subtitle = "Diagnostics usage & subscription terms",
                    onClick = {
                        showLegalDialog = "Terms and Conditions" to TERMS_SUMMARY
                    },
                )
            }
        }

        // Hidden Triple-Tap Lock Icon
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(
                    onClick = {
                        val now = System.currentTimeMillis()
                        if (now - lastTapMs <= 1200L) {
                            tapCount++
                        } else {
                            tapCount = 1
                        }
                        lastTapMs = now
                        if (tapCount >= 3) {
                            tapCount = 0
                            onOpenAdminLogin()
                        }
                    },
                    modifier = Modifier.testTag("admin_lock_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Admin access lock",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Select Language") },
            text = {
                Column {
                    listOf("en" to "English", "ur" to "Urdu", "ar" to "Arabic").forEach { (code, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetLanguage(code)
                                    showLanguageDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = preferences.languageCode == code, onClick = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text("Close") }
            },
        )
    }

    if (showDnsDialog) {
        var customPrimary by remember { mutableStateOf(preferences.customDnsPrimary) }
        var customSecondary by remember { mutableStateOf(preferences.customDnsSecondary) }
        AlertDialog(
            onDismissRequest = { showDnsDialog = false },
            title = { Text("DNS Resolver Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DnsPreset.entries.forEach { preset ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (preferences.dnsPreset == preset) ext.accentBlue.copy(alpha = 0.12f) else ext.cardBackground,
                            border = BorderStroke(1.dp, if (preferences.dnsPreset == preset) ext.accentBlue else ext.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSetDnsPreset(preset) },
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = preferences.dnsPreset == preset, onClick = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(preset.label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    if (preferences.dnsPreset == DnsPreset.CUSTOM) {
                        OutlinedTextField(
                            value = customPrimary,
                            onValueChange = { customPrimary = it },
                            label = { Text("Primary DNS") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = customSecondary,
                            onValueChange = { customSecondary = it },
                            label = { Text("Secondary DNS") },
                            singleLine = true,
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (preferences.dnsPreset == DnsPreset.CUSTOM) {
                        onSetCustomDns(customPrimary, customSecondary)
                    }
                    showDnsDialog = false
                }) { Text("Save") }
            },
        )
    }

    if (showTimerDialog) {
        PremiumTimerDialog(
            userProfile = userProfile,
            onDismiss = { showTimerDialog = false },
            onGoToBonus = onNavigateToBonus,
            onGoToPremium = onNavigateToPremium,
        )
    }

    if (showUpdateGuideDialog) {
        AppUpdateGuideDialog(
            onDismiss = { showUpdateGuideDialog = false },
            onSpeakGuide = onSpeakGuide,
            onStopVoice = onStopVoice,
            onLinkUnavailable = onLinkUnavailable,
        )
    }

    showLegalDialog?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { showLegalDialog = null },
            title = { Text(title) },
            text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { showLegalDialog = null }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    switchTestTag: String? = null,
) {
    val ext = LocalNetFastColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = ext.accentBlue, modifier = Modifier.size(19.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier,
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNetFastColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = ext.accentBlue, modifier = Modifier.size(19.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private const val PRIVACY_SUMMARY =
    "NET FAST generates a cryptographically random installation ID (NETFAST-XXXXXXXXXXXX) without using IMEI or invasive device fingerprinting. " +
        "Network traffic payloads and browsing history are never logged."

private const val TERMS_SUMMARY =
    "NET FAST provides genuine speed tests, DNS latency benchmarking, real-time ping/jitter/packet-loss monitoring, and foreground connection stability tracking. " +
        "NET FAST never modifies game files or anti-cheat systems and does not guarantee specific ping values. Premium keys are verified securely before activation."
