package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppSettingsModel
import com.example.model.NetworkTelemetry
import com.example.model.OneTapBoostReport
import com.example.model.OptimizationSessionState
import com.example.model.UserProfile
import com.example.security.UserAppPreferences
import com.example.ui.components.ColorfulShieldBoltEmblem
import com.example.ui.components.GlassNavyCard
import com.example.ui.components.NetFastBrandLogo
import com.example.ui.components.StaggeredCardEntrance
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryTile
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.IndigoAccent
import com.example.ui.theme.LocalNetFastColors
import com.example.ui.theme.VioletGlow
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    userProfile: UserProfile,
    optimizationState: OptimizationSessionState,
    telemetry: NetworkTelemetry,
    preferences: UserAppPreferences,
    appSettings: AppSettingsModel,
    onStartOptimization: () -> Unit,
    onStopOptimization: () -> Unit,
    onRunOneTapBoost: () -> Unit,
    onBenchmarkDns: () -> Unit,
    onToggleGamingMode: (Boolean) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleVoiceGuidance: (Boolean) -> Unit = {},
    onProbeLatency: () -> Unit,
    onRunSpeedTest: () -> Unit,
    onNavigateToGaming: () -> Unit,
    onNavigateToPremium: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNetFastColors.current
    val context = LocalContext.current
    var showDnsSheet by remember { mutableStateOf(false) }

    val pulseTransition = rememberInfiniteTransition(label = "center_logo_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "pulse_scale",
    )
    val orbitAngle by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit_angle",
    )
    val radarWave by pulseTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Restart),
        label = "radar_wave",
    )

    val isMonitoring = optimizationState is OptimizationSessionState.Monitoring
    val isOptimizing = optimizationState is OptimizationSessionState.Optimizing || telemetry.isOptimizing
    val isOnline = telemetry.networkInfo.isOnline

    val targetStatusColor = when {
        isOptimizing -> ext.accentCyan
        isMonitoring -> ext.success
        optimizationState is OptimizationSessionState.Unavailable -> ext.danger
        !isOnline -> ext.warning
        else -> ext.accentBlue
    }
    val statusColor by animateColorAsState(
        targetValue = targetStatusColor,
        animationSpec = tween(350),
        label = "status_color_anim",
    )
    val statusLabel = when {
        isOptimizing -> "Optimizing"
        isMonitoring -> "Monitoring"
        optimizationState is OptimizationSessionState.Unavailable -> "Unavailable"
        !isOnline -> "Offline"
        else -> "Ready • ${telemetry.networkInfo.transportLabel}"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 640.dp)
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Clean Top Header (Logo, App Name, Premium Button, Theme Toggle, Settings)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NetFastBrandLogo(iconSize = 28.dp, showSubtitle = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (userProfile.isCurrentlyPremium) ext.success.copy(alpha = 0.14f) else ext.accentBlue,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onNavigateToPremium)
                            .testTag("header_premium_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = "Premium",
                                tint = if (userProfile.isCurrentlyPremium) ext.success else Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (userProfile.isCurrentlyPremium) "PRO" else "Premium",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (userProfile.isCurrentlyPremium) ext.success else Color.White,
                            )
                        }
                    }
                    IconButton(
                        onClick = { onToggleVoiceGuidance(!preferences.voiceGuidanceEnabled) },
                        modifier = Modifier.testTag("dashboard_voice_toggle"),
                    ) {
                        Icon(
                            imageVector = if (preferences.voiceGuidanceEnabled) {
                                Icons.AutoMirrored.Filled.VolumeUp
                            } else {
                                Icons.AutoMirrored.Filled.VolumeOff
                            },
                            contentDescription = "Toggle Voice Guidance",
                            tint = if (preferences.voiceGuidanceEnabled) ext.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = { onToggleDarkTheme(!preferences.darkTheme) },
                        modifier = Modifier.testTag("dashboard_theme_toggle"),
                    ) {
                        Icon(
                            imageVector = if (preferences.darkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = "Switch Theme",
                            tint = ext.accentBlue,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onNavigateToSettings,
                        modifier = Modifier.testTag("dashboard_settings_shortcut"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Optional Owner Announcement
        if (appSettings.announcement.isNotBlank()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = ext.accentBlue.copy(alpha = if (ext.isDark) 0.16f else 0.08f),
                    border = BorderStroke(1.dp, ext.accentBlue.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = ext.accentBlue, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = appSettings.announcement,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // CENTERPIECE: Large Circular Start Optimization Orb + Status + Stop Button
        item {
            StaggeredCardEntrance(index = 0) {
            GlassNavyCard(highlightBorder = isMonitoring || isOptimizing) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AnimatedContent(
                        targetState = statusLabel,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                        label = "status_pill_anim",
                    ) { animatedStatus ->
                        StatusPill(
                            text = animatedStatus,
                            color = statusColor,
                            modifier = Modifier.testTag("optimization_status_pill"),
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(172.dp)
                            .scale(if (isMonitoring || isOptimizing) pulseScale else 1f)
                            .clip(CircleShape)
                            .clickable {
                                if (isMonitoring) onStopOptimization() else onStartOptimization()
                            }
                            .testTag("optimization_power_orb"),
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = size.minDimension * 0.45f

                            if (isMonitoring || isOptimizing) {
                                val waveAlpha = (1f - radarWave) * 0.5f + 0.08f
                                drawCircle(
                                    color = statusColor.copy(alpha = waveAlpha),
                                    radius = size.minDimension * 0.48f * radarWave,
                                    center = center,
                                    style = Stroke(width = 2.dp.toPx()),
                                )
                            }

                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        ElectricBlue.copy(alpha = if (ext.isDark) 0.28f else 0.14f),
                                        CyanPulse.copy(alpha = 0.08f),
                                        Color.Transparent,
                                    ),
                                    center = center,
                                    radius = size.minDimension * 0.50f,
                                ),
                            )

                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = if (isMonitoring) {
                                        listOf(EmeraldBright, CyanPulse, ElectricBlue, EmeraldBright)
                                    } else {
                                        listOf(ElectricBlue, CyanPulse, VioletGlow, EmeraldBright, ElectricBlue)
                                    },
                                ),
                                startAngle = orbitAngle,
                                sweepAngle = if (isMonitoring || isOptimizing) 320f else 260f,
                                useCenter = false,
                                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                                topLeft = Offset(center.x - radius, center.y - radius),
                                size = Size(radius * 2, radius * 2),
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = if (ext.isDark) Color(0xFF0E1A36) else Color.White,
                            shadowElevation = if (ext.isDark) 0.dp else 8.dp,
                            border = BorderStroke(
                                width = 1.5.dp,
                                brush = Brush.linearGradient(
                                    listOf(ElectricBlue.copy(alpha = 0.55f), CyanPulse.copy(alpha = 0.65f))
                                ),
                            ),
                            modifier = Modifier.size(120.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(8.dp),
                            ) {
                                if (isOptimizing) {
                                    CircularProgressIndicator(
                                        color = ext.accentBlue,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(34.dp),
                                    )
                                } else {
                                    ColorfulShieldBoltEmblem(
                                        modifier = Modifier.size(44.dp),
                                        accentColors = if (isMonitoring) {
                                            listOf(EmeraldBright, CyanPulse, ElectricBlue)
                                        } else {
                                            listOf(ElectricBlue, CyanPulse, IndigoAccent, VioletGlow)
                                        },
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = when {
                                        isOptimizing -> "OPTIMIZING"
                                        isMonitoring -> "MONITORING"
                                        else -> "OPTIMIZE"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onStartOptimization,
                            enabled = !isMonitoring && !isOptimizing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("start_optimization_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start Optimization", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onStopOptimization,
                            enabled = isMonitoring || isOptimizing,
                            modifier = Modifier
                                .weight(0.75f)
                                .height(48.dp)
                                .testTag("stop_optimization_button"),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Stop", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (optimizationState is OptimizationSessionState.Monitoring) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${optimizationState.networkInfo.transportLabel} • DNS ${optimizationState.activeDnsLabel} • RX ${optimizationState.rxBytes / 1024} KB",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.accentCyan,
                        )
                    } else if (telemetry.optimizationStepLabel != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = telemetry.optimizationStepLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.accentCyan,
                        )
                    }
                }
            }
            }
        }

        // ONE TAP BOOST Card + Genuine Before-and-After Report
        item {
            StaggeredCardEntrance(index = 1) {
            GlassNavyCard(highlightBorder = telemetry.latestBoostReport != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "One Tap Boost",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = telemetry.optimizationStepLabel
                                ?: "Diagnose network health, benchmark DNS, clear stale sockets & verify speed",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = onRunOneTapBoost,
                    enabled = !telemetry.isOptimizing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("one_tap_boost_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (telemetry.isOptimizing) "Optimizing Network..." else "One Tap Boost",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }

                AnimatedVisibility(visible = telemetry.isOptimizing) {
                    Column {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50)),
                            color = ext.accentBlue,
                            trackColor = ext.cardBorder,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = telemetry.latestBoostReport != null,
                    enter = fadeIn(tween(260)) + expandVertically(),
                    exit = fadeOut(tween(180)) + shrinkVertically(),
                ) {
                    telemetry.latestBoostReport?.let { report ->
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            BoostReportSummaryCard(report = report)
                        }
                    }
                }
            }
            }
        }

        // Live Speed & Latency Metrics + Speed Test / Ping Test shortcuts
        item {
            GlassNavyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "LIVE SPEED & LATENCY",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.accentBlue,
                    )
                    StatusPill(
                        text = telemetry.stabilityLabel,
                        color = if (telemetry.pingMs == null) MaterialTheme.colorScheme.onSurfaceVariant else ext.success,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TelemetryTile(
                        label = "DOWNLOAD",
                        value = String.format(Locale.US, "%.2f Mbps", telemetry.downloadMbps),
                        accent = ext.accentCyan,
                        icon = Icons.Filled.ArrowDownward,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryTile(
                        label = "UPLOAD",
                        value = String.format(Locale.US, "%.2f Mbps", telemetry.uploadMbps),
                        accent = ext.accentBlue,
                        icon = Icons.Filled.ArrowUpward,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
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

                telemetry.errorMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.warning,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onRunSpeedTest,
                        enabled = !telemetry.isSpeedTesting,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("speed_test_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (telemetry.isSpeedTesting) "Testing..." else "Speed Test",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    OutlinedButton(
                        onClick = onProbeLatency,
                        enabled = !telemetry.isProbing,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("probe_latency_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Filled.NetworkPing, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (telemetry.isProbing) "Testing..." else "Ping Test",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }

        // Quick Tools: DNS Optimization, Network Monitor, PUBG Gaming Mode, Premium
        item {
            GlassNavyCard {
                Text(
                    text = "OPTIMIZATION TOOLS",
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.accentBlue,
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickToolShortcutCard(
                        title = "DNS Optimization",
                        subtitle = telemetry.optimizedDnsLabel ?: preferences.dnsPreset.label,
                        icon = Icons.Filled.Dns,
                        accent = ext.accentBlue,
                        onClick = {
                            onBenchmarkDns()
                            showDnsSheet = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dns_optimization_button"),
                    )
                    QuickToolShortcutCard(
                        title = "Network Monitor",
                        subtitle = if (isMonitoring) "Monitoring active" else "Tap to start monitor",
                        icon = Icons.Filled.MonitorHeart,
                        accent = if (isMonitoring) ext.success else ext.accentCyan,
                        onClick = {
                            if (isMonitoring) onStopOptimization() else onStartOptimization()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("network_monitor_shortcut"),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(ext.accentIndigo.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = ext.accentIndigo, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("PUBG Gaming Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Ping, jitter & stability diagnostics",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = preferences.gamingModeEnabled,
                        onCheckedChange = onToggleGamingMode,
                        modifier = Modifier.testTag("gaming_mode_switch"),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onNavigateToGaming,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("gaming_shortcut_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Filled.SportsEsports, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("PUBG Gaming Mode", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = onNavigateToPremium,
                        modifier = Modifier
                            .weight(0.85f)
                            .height(48.dp)
                            .testTag("premium_shortcut_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Filled.WorkspacePremium, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Premium", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    if (showDnsSheet) {
        ModalBottomSheet(onDismissRequest = { showDnsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "DNS Optimization",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "Real measured TCP latency across public resolvers. Fastest resolver is applied to NET FAST probes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (telemetry.dnsResults.isEmpty()) {
                    Text(
                        text = if (telemetry.isOptimizing) "Benchmarking resolvers..." else "Tap Re-Benchmark to measure live DNS latency.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.accentCyan,
                    )
                } else {
                    telemetry.dnsResults.forEachIndexed { idx, entry ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (idx == 0) ext.success.copy(alpha = 0.12f) else ext.cardBackground,
                            border = BorderStroke(1.dp, if (idx == 0) ext.success else ext.cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(entry.preset.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(entry.host, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = entry.latencyMs?.let { "${it.toInt()} ms" } ?: "Unreachable",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (idx == 0) ext.success else ext.accentBlue,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onBenchmarkDns,
                        enabled = !telemetry.isOptimizing,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text(if (telemetry.isOptimizing) "Testing..." else "Re-Benchmark")
                    }
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                            }.onFailure {
                                runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                    ) {
                        Text("Android Private DNS")
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun QuickToolShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNetFastColors.current
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (ext.isDark) ext.cardElevated else Color(0xFFF7FAFF),
        border = BorderStroke(1.dp, ext.cardBorder),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BoostReportSummaryCard(report: OneTapBoostReport) {
    val ext = LocalNetFastColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = ext.success.copy(alpha = if (ext.isDark) 0.14f else 0.08f),
        border = BorderStroke(1.dp, ext.success.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("boost_report_card"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ext.success, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Before vs After Report (${report.networkInfo.transportLabel})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ext.success,
                )
            }
            val pingLine = "Ping: ${report.beforePingMs?.toInt() ?: "--"} ms -> ${report.afterPingMs?.toInt() ?: "--"} ms"
            val dlLine = "Download: ${report.beforeDownloadMbps?.let { String.format(Locale.US, "%.2f", it) } ?: "--"} -> ${report.afterDownloadMbps?.let { String.format(Locale.US, "%.2f", it) } ?: "--"} Mbps"
            Text(text = "$pingLine  •  $dlLine", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            report.appliedActions.forEach { action ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ext.success, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(action, style = MaterialTheme.typography.bodyMedium)
                }
            }
            report.detectedIssues.firstOrNull()?.let { issue ->
                Text(
                    text = "Note: $issue",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
