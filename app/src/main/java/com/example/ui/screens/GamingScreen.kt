package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DnsPreset
import com.example.model.GameRouteItem
import com.example.model.GameSource
import com.example.model.NetworkTelemetry
import com.example.model.SupportedGame
import com.example.model.UserProfile
import com.example.model.WireGuardProfile
import com.example.model.WireGuardTunnelState
import com.example.network.NetworkTelemetryEngine
import com.example.security.UserAppPreferences
import com.example.ui.components.GlassNavyCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryTile
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNetFastColors
import java.util.Locale

@Composable
fun GamingScreen(
    userProfile: UserProfile,
    preferences: UserAppPreferences,
    telemetry: NetworkTelemetry,
    games: List<GameRouteItem> = GameRouteItem.builtInGames,
    activeGame: GameRouteItem = GameRouteItem.fromSupportedGame(preferences.selectedGame),
    wireGuardProfile: WireGuardProfile? = null,
    wireGuardState: WireGuardTunnelState = WireGuardTunnelState.Disconnected,
    onSelectGame: (SupportedGame) -> Unit = {},
    onSelectGameItem: (GameRouteItem) -> Unit = { item ->
        SupportedGame.entries.firstOrNull { it.id == item.id }?.let(onSelectGame)
    },
    onAddCustomGame: (String, String, Int, String) -> Unit = { _, _, _, _ -> },
    onDeleteCustomGame: (String) -> Unit = {},
    onToggleGamingMode: (Boolean) -> Unit,
    onSelectDnsPreset: (DnsPreset) -> Unit,
    onRunGameProbe: () -> Unit,
    onRunDnsBenchmark: () -> Unit,
    onImportWireGuardConfig: (String, String) -> Result<WireGuardProfile> = { _, _ ->
        Result.failure(UnsupportedOperationException("Not configured"))
    },
    onClearWireGuardProfile: () -> Unit = {},
    onToggleWireGuardTunnel: (Boolean) -> Unit = {},
    onNavigateToPremium: () -> Unit,
    onNavigateToBonus: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val ext = LocalNetFastColors.current
    val context = LocalContext.current
    val isPremium = userProfile.isCurrentlyPremium

    var showAddGameDialog by remember { mutableStateOf(false) }
    var showPasteConfigDialog by remember { mutableStateOf(false) }
    var showPremiumRequiredDialog by remember { mutableStateOf(false) }
    var importErrorMessage by remember { mutableStateOf<String?>(null) }

    val builtInAndAdminGames = remember(games) {
        games.filter { it.resolvedSource != GameSource.USER_CUSTOM }
    }
    val customGames = remember(games) {
        games.filter { it.resolvedSource == GameSource.USER_CUSTOM }
    }

    val troubleshootingTips = remember(telemetry, activeGame) {
        NetworkTelemetryEngine.generateGamingTroubleshootingTips(telemetry, activeGame)
    }

    val confPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val fileName = resolveDisplayName(context, uri) ?: "Gaming Profile"
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Could not read selected file.")
            onImportWireGuardConfig(fileName, text)
        }.onSuccess { result ->
            result.onSuccess {
                importErrorMessage = null
            }.onFailure { err ->
                importErrorMessage = err.localizedMessage ?: "Invalid WireGuard .conf file."
            }
        }.onFailure { err ->
            importErrorMessage = err.localizedMessage ?: "Failed to open configuration file."
        }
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PUBG & Gaming Mode",
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Text(
                        text = "Ping, jitter, multi-game routing & DNS tuning",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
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

        // Target Game Profile Selector (Built-in + Admin + User Custom Games)
        item {
            GlassNavyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "TARGET GAME PROFILE",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.accentBlue,
                    )
                    OutlinedButton(
                        onClick = { showAddGameDialog = true },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("gaming_add_game_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Game", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    builtInAndAdminGames.chunked(2).forEach { rowGames ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowGames.forEach { game ->
                                val selected = activeGame.id == game.id
                                val isAdminPublished = game.resolvedSource == GameSource.ADMIN
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectGameItem(game) },
                                    label = {
                                        Text(
                                            text = if (isAdminPublished) "${game.title} • Live" else game.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isAdminPublished) Icons.Filled.Public else Icons.Filled.SportsEsports,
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

                if (customGames.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "MY CUSTOM GAMES",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        customGames.forEach { game ->
                            val selected = activeGame.id == game.id
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) ext.accentBlue.copy(alpha = 0.12f) else ext.cardBackground,
                                border = BorderStroke(1.dp, if (selected) ext.accentBlue else ext.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectGameItem(game) }
                                    .testTag("game_chip_${game.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            Icons.Filled.SportsEsports,
                                            contentDescription = null,
                                            tint = if (selected) ext.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = game.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            )
                                            Text(
                                                text = "${game.probeHost}:${game.probePort}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDeleteCustomGame(game.id) },
                                        modifier = Modifier.testTag("delete_custom_game_${game.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Delete custom game ${game.title}",
                                            tint = ext.danger,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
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
                            text = "Tracks ping, jitter, and packet loss for ${activeGame.title}",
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

        // Optional WireGuard Connectivity Card (Premium-Gated)
        item {
            val isConnected = wireGuardState is WireGuardTunnelState.Connected
            val isConnecting = wireGuardState is WireGuardTunnelState.Connecting
            GlassNavyCard(
                highlightBorder = isConnected,
                modifier = Modifier.testTag("gaming_wireguard_card"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = if (isConnected) ext.success else ext.accentBlue,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "OPTIONAL WIREGUARD TUNNEL",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isConnected) ext.success else ext.accentBlue,
                        )
                    }
                    StatusPill(
                        text = if (isPremium) "PRO READY" else "PRO LOCK",
                        color = if (isPremium) ext.success else ext.warning,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Optional WireGuard profile routing for ${activeGame.title} and online matches. Default PUBG diagnostics above remain active without enabling WireGuard.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val statusLabel = when (wireGuardState) {
                            is WireGuardTunnelState.Connected -> "Connected • ${wireGuardState.endpoint}"
                            is WireGuardTunnelState.Connecting -> "Connecting ${wireGuardState.profileName}..."
                            is WireGuardTunnelState.Error -> "Error: ${wireGuardState.message}"
                            WireGuardTunnelState.Disconnected -> if (wireGuardProfile != null) {
                                "Ready • ${wireGuardProfile.profileName}"
                            } else {
                                "No .conf profile loaded"
                            }
                        }
                        Text(
                            text = if (isConnected) "WireGuard Tunnel Active" else "WireGuard Connectivity",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (wireGuardState is WireGuardTunnelState.Error) ext.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = isConnected || isConnecting,
                        onCheckedChange = { wantOn ->
                            if (!isPremium) {
                                showPremiumRequiredDialog = true
                            } else if (wantOn && wireGuardProfile == null) {
                                showPasteConfigDialog = true
                            } else {
                                onToggleWireGuardTunnel(wantOn)
                            }
                        },
                        modifier = Modifier.testTag("wireguard_tunnel_switch"),
                    )
                }

                if (isConnecting) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = ext.accentBlue,
                        trackColor = ext.cardBorder,
                    )
                }

                if (wireGuardState is WireGuardTunnelState.Connected) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TelemetryTile(
                            label = "WG RX",
                            value = formatWireGuardBytes(wireGuardState.rxBytes),
                            accent = ext.success,
                            modifier = Modifier.weight(1f),
                        )
                        TelemetryTile(
                            label = "WG TX",
                            value = formatWireGuardBytes(wireGuardState.txBytes),
                            accent = ext.accentBlue,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (!importErrorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = importErrorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.danger,
                    )
                }

                if (wireGuardProfile != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = ext.cardBackground,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = wireGuardProfile.profileName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Endpoint: ${wireGuardProfile.endpointSummary}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = ext.accentBlue,
                                )
                                Text(
                                    text = "Address: ${wireGuardProfile.interfaceAddress} • DNS: ${wireGuardProfile.dnsSummary}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = onClearWireGuardProfile,
                                modifier = Modifier.testTag("wireguard_clear_profile_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Remove WireGuard profile",
                                    tint = ext.danger,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            if (!isPremium) {
                                showPremiumRequiredDialog = true
                            } else {
                                confPickerLauncher.launch(arrayOf("*/*"))
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("wireguard_import_file_button"),
                    ) {
                        Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import .conf", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = {
                            if (!isPremium) {
                                showPremiumRequiredDialog = true
                            } else {
                                showPasteConfigDialog = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPremium) ext.accentBlue else ext.warning,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("wireguard_paste_button"),
                    ) {
                        Icon(
                            imageVector = if (isPremium) Icons.Filled.ContentPaste else Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPremium) "Paste Config" else "Unlock PRO",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }

    if (showAddGameDialog) {
        AddCustomGameDialog(
            onDismiss = { showAddGameDialog = false },
            onSave = { title, host, port, tip ->
                onAddCustomGame(title, host, port, tip)
                showAddGameDialog = false
            },
        )
    }

    if (showPasteConfigDialog) {
        PasteWireGuardConfigDialog(
            initialName = wireGuardProfile?.profileName ?: "${activeGame.title} WG",
            initialConfig = wireGuardProfile?.rawConfig ?: "",
            onDismiss = { showPasteConfigDialog = false },
            onSave = { name, raw ->
                val res = onImportWireGuardConfig(name, raw)
                if (res.isSuccess) {
                    importErrorMessage = null
                    showPasteConfigDialog = false
                    Result.success(Unit)
                } else {
                    Result.failure(res.exceptionOrNull() ?: IllegalArgumentException("Invalid WireGuard config."))
                }
            },
        )
    }

    if (showPremiumRequiredDialog) {
        AlertDialog(
            onDismissRequest = { showPremiumRequiredDialog = false },
            title = {
                Text("Premium Feature", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Text(
                    "Optional WireGuard Tunnel is available with a NET FAST Premium pass. Unlock Premium via a plan key or complete an easy social task in the Bonus tab to get a free key.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPremiumRequiredDialog = false
                        onNavigateToPremium()
                    },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Go to Premium")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPremiumRequiredDialog = false
                        onNavigateToBonus()
                    },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Free Bonus")
                }
            },
            modifier = Modifier.testTag("wireguard_premium_dialog"),
        )
    }
}

@Composable
private fun AddCustomGameDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Int, String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("1.1.1.1") }
    var portText by remember { mutableStateOf("443") }
    var tip by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Game", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMsg = null },
                    label = { Text("Game Name (e.g. Valorant Mobile)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_game_name_input"),
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it; errorMsg = null },
                    label = { Text("Server Host or IP (e.g. 1.1.1.1)") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_game_host_input"),
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { v -> portText = v.filter { it.isDigit() }.take(5); errorMsg = null },
                    label = { Text("Port (1 - 65535)") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_game_port_input"),
                )
                OutlinedTextField(
                    value = tip,
                    onValueChange = { tip = it },
                    label = { Text("Note / Region Tip (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_game_tip_input"),
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalNetFastColors.current.danger,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanHost = host.trim()
                    val port = portText.toIntOrNull() ?: 443
                    if (cleanTitle.length < 2) {
                        errorMsg = "Enter a game name (at least 2 characters)."
                    } else if (cleanHost.length < 3) {
                        errorMsg = "Enter a valid server host or IP."
                    } else if (port !in 1..65535) {
                        errorMsg = "Enter a valid port between 1 and 65535."
                    } else {
                        onSave(cleanTitle, cleanHost, port, tip)
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_custom_game_button"),
            ) {
                Text("Save Game")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Cancel")
            }
        },
        modifier = Modifier.testTag("add_custom_game_dialog"),
    )
}

@Composable
private fun PasteWireGuardConfigDialog(
    initialName: String,
    initialConfig: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Result<Unit>,
) {
    var profileName by remember { mutableStateOf(initialName) }
    var rawConfig by remember { mutableStateOf(initialConfig) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("WireGuard Configuration", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    label = { Text("Profile Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wireguard_profile_name_input"),
                )
                OutlinedTextField(
                    value = rawConfig,
                    onValueChange = { rawConfig = it; errorMsg = null },
                    label = { Text("Paste .conf ([Interface] & [Peer])") },
                    minLines = 6,
                    maxLines = 10,
                    textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wireguard_config_text_input"),
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalNetFastColors.current.danger,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val res = onSave(profileName, rawConfig)
                    res.onFailure { err ->
                        errorMsg = err.localizedMessage ?: "Invalid WireGuard .conf format."
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("wireguard_save_config_button"),
            ) {
                Text("Save Profile")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Cancel")
            }
        },
        modifier = Modifier.testTag("wireguard_paste_dialog"),
    )
}

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }.getOrNull()
}

private fun formatWireGuardBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}
