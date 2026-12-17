package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DnsPreset
import com.example.model.NetworkTelemetry
import com.example.model.SupportedGame
import com.example.model.UserProfile
import com.example.network.NetworkTelemetryEngine
import com.example.security.UserAppPreferences
import com.example.ui.components.GlassNavyCard
import com.example.ui.components.StaggeredCardEntrance
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryTile
import com.example.ui.theme.LocalNetFastColors
import java.util.Locale

@Composable
fun GamingScreen(
    userProfile: UserProfile,
    preferences: UserAppPreferences,
    telemetry: NetworkTelemetry,
    onSelectGame: (SupportedGame) -> Unit,
    onToggleGamingMode: (Boolean) -> Unit,
    onSelectDnsPreset: (DnsPreset) -> Unit,
    onRunGameProbe: () -> Unit,
    onRunDnsBenchmark: () -> Unit,
    onNavigateToPremium: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNetFastColors.current
    val isPremium = userProfile.isCurrentlyPremium
    val troubleshootingTips = remember(telemetry, preferences.selectedGame) {
        NetworkTelemetryEngine.generateGamingTroubleshootingTips(telemetry, preferences.selectedGame)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 640.dp)
            .testTag("gaming_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "PUBG & Gaming Mode",
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Text(
                        text = "Ping, jitter, packet-loss diagnostics & DNS tuning",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusPill(
                    text = if (isPremium) "PRO" else "FREE",
                    color = if (isPremium) ext.success else ext.accentBlue,
                )
            }
        }

        // Anti-cheat & honest diagnostics notice
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = ext.success.copy(alpha = if (ext.isDark) 0.14f else 0.08f),
                border = BorderStroke(1.dp, ext.success.copy(alpha = 0.40f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = ext.success, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "100% Anti-Cheat Safe: Monitors connection stability and DNS latency only. Never modifies game files, memory, or gameplay.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Target Game Profile Selector
        item {
            GlassNavyCard {
                Text(
                    text = "TARGET GAME PROFILE",
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.accentBlue,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SupportedGame.entries.chunked(2).forEach { rowGames ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowGames.forEach { game ->
                                val selected = preferences.selectedGame == game
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectGame(game) },
                                    label = { Text(game.title, style = MaterialTheme.typography.labelMedium) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.SportsEsports,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("game_chip_${game.id}"),
                                )
                            }
                            if (rowGames.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Ping, Jitter, Packet Loss & Quality Indicator
        item {
            GlassNavyCard(highlightBorder = preferences.gamingModeEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gaming Stability Monitor",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Tracks ping, jitter, and packet loss for ${preferences.selectedGame.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = preferences.gamingModeEnabled,
                        onCheckedChange = onToggleGamingMode,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TelemetryTile(
                        label = "PING",
                        value = telemetry.pingMs?.let { String.format(Locale.US, "%.0f ms", it) } ?: "-- ms",
                        accent = ext.success,
                        icon = Icons.Filled.NetworkPing,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryTile(
                        label = "JITTER",
                        value = telemetry.jitterMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "-- ms",
                        accent = ext.accentIndigo,
                        icon = Icons.Filled.GraphicEq,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryTile(
                        label = "LOSS",
                        value = telemetry.packetLossPercent?.let { String.format(Locale.US, "%.0f%%", it) } ?: "--%",
                        accent = if ((telemetry.packetLossPercent ?: 0.0) > 2.0) ext.danger else ext.success,
                        modifier = Modifier.weight(0.85f),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                AnimatedVisibility(visible = telemetry.isProbing) {
                    Column {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(4.dp),
                            color = ext.accentBlue,
                            trackColor = ext.cardBorder,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedContent(
                        targetState = telemetry.stabilityLabel,
                        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                        label = "gaming_quality_anim",
                    ) { quality ->
                        StatusPill(
                            text = "Quality: $quality",
                            color = when (quality) {
                                "Excellent", "Stable" -> ext.success
                                "Moderate" -> ext.warning
                                "Unstable", "Offline", "Unreachable" -> ext.danger
                                else -> ext.accentBlue
                            },
                        )
                    }
                    Button(
                        onClick = onRunGameProbe,
                        enabled = !telemetry.isProbing,
                        colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("gaming_probe_button"),
                    ) {
                        Icon(Icons.Filled.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (telemetry.isProbing) "Measuring..." else "Run Probe", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Safe Troubleshooting Suggestions
        item {
            GlassNavyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ext.accentBlue, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "STABILITY RECOMMENDATIONS",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.accentBlue,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                troubleshootingTips.forEach { tip ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.padding(vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = ext.success,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = tip,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        // DNS Resolver Optimization
        item {
            GlassNavyCard(highlightBorder = isPremium) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "DNS OPTIMIZATION PROFILE",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.accentBlue,
                    )
                    OutlinedButton(
                        onClick = onRunDnsBenchmark,
                        enabled = !telemetry.isOptimizing,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (telemetry.isOptimizing) "Testing..." else "Find Fastest")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                DnsPreset.entries.filter { it != DnsPreset.CUSTOM }.forEach { preset ->
                    val active = preferences.dnsPreset == preset
                    val measured = telemetry.dnsResults.firstOrNull { it.preset == preset }?.latencyMs
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (active) ext.accentBlue.copy(alpha = 0.12f) else ext.cardBackground,
                        border = BorderStroke(1.dp, if (active) ext.accentBlue else ext.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clickable { onSelectDnsPreset(preset) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Dns,
                                    contentDescription = null,
                                    tint = if (active) ext.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(preset.label, style = MaterialTheme.typography.bodyMedium, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                            }
                            if (measured != null) {
                                Text(
                                    text = "${measured.toInt()} ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.success,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                if (!isPremium) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onNavigateToPremium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("gaming_unlock_premium_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                    ) {
                        Text("UPGRADE TO PREMIUM", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
