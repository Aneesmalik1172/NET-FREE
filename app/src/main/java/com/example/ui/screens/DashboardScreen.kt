package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.example.contact.OwnerContactHelper
import com.example.model.AppSettingsModel
import com.example.model.NetworkTelemetry
import com.example.model.OneTapBoostReport
import com.example.model.OptimizationSessionState
import com.example.model.UserProfile
import com.example.security.UserAppPreferences
import com.example.ui.components.ColorfulShieldBoltEmblem
import com.example.ui.components.GmailLogoButton
import com.example.ui.components.NetFastBrandLogo
import com.example.ui.components.StatusPill
import com.example.ui.components.WhatsAppLogoButton
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.IndigoAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNetFastColors
import com.example.ui.theme.VioletGlow
import java.util.Locale

@Composable
fun DashboardScreen(
    userProfile: UserProfile,
    optimizationState: OptimizationSessionState,
    telemetry: NetworkTelemetry,
    preferences: UserAppPreferences,
    appSettings: AppSettingsModel,
    onStartOptimization: () -> Unit,
    onStopOptimization: () -> Unit,
    onBenchmarkDns: () -> Unit = {},
    onToggleGamingMode: (Boolean) -> Unit = {},
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleVoiceGuidance: (Boolean) -> Unit = {},
    onProbeLatency: () -> Unit = {},
    onRunSpeedTest: () -> Unit = {},
    onNavigateToGaming: () -> Unit = {},
    onNavigateToPremium: () -> Unit,
    onNavigateToBonus: () -> Unit = {},
    onNavigateToSettings: () -> Unit,
    welcomeGiftClaimed: Boolean = false,
    showPremiumExpiredDialog: Boolean = false,
    onDismissPremiumExpiredDialog: () -> Unit = {},
    onContactUnavailable: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val ext = LocalNetFastColors.current
    val context = LocalContext.current

    val isMonitoring = optimizationState is OptimizationSessionState.Monitoring
    val isOptimizing = optimizationState is OptimizationSessionState.Optimizing || telemetry.isOptimizing
    val isOnline = telemetry.networkInfo.isOnline

    // Clear 3-state connection language for users
    val statusLabel = when {
        isOptimizing -> "OPTIMIZING"
        isMonitoring -> "CONNECTED"
        else -> "DISCONNECTED"
    }

    val targetStatusColor = when {
        isOptimizing -> ext.accentCyan
        isMonitoring -> ext.success
        !isOnline -> ext.warning
        else -> ext.accentBlue
    }
    val statusColor by animateColorAsState(
        targetValue = targetStatusColor,
        animationSpec = tween(320),
        label = "status_color_anim",
    )

    // Lightweight optimization: animate continuously only when optimizing or connected
    var pulseScale = 1f
    var orbitAngle = -90f
    var radarWave = 0.72f
    if (isOptimizing) {
        val transition = rememberInfiniteTransition(label = "orb_optimizing_anim")
        orbitAngle = transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1050, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "orbit_spin",
        ).value
        pulseScale = transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(
                animation = tween(850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "pulse_opt",
        ).value
        radarWave = transition.animateFloat(
            initialValue = 0.70f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1350, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "radar_opt",
        ).value
    } else if (isMonitoring) {
        val transition = rememberInfiniteTransition(label = "orb_connected_anim")
        pulseScale = transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.028f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "pulse_connected",
        ).value
        radarWave = transition.animateFloat(
            initialValue = 0.78f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "radar_connected",
        ).value
    }

    val ringSweepTarget = when {
        isMonitoring -> 360f
        isOptimizing -> parseOptimizationProgressSweep(telemetry.optimizationStepLabel)
        else -> 0f
    }
    val animatedRingSweep by animateFloatAsState(
        targetValue = ringSweepTarget,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 260f),
        label = "ring_sweep_progress",
    )

    val subtleBgGradient = if (ext.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0A1328),
                MaterialTheme.colorScheme.background,
                Color(0xFF081022),
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFF3F8FF),
                Color(0xFFFFFFFF),
                Color(0xFFF6FAFF),
            )
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(subtleBgGradient)
            .drawBehind {
                // Soft ambient radial glow centered across the screen so tall phones feel balanced edge-to-edge
                val centerOffset = Offset(size.width / 2f, size.height * 0.50f)
                val glowRadius = size.minDimension * 0.92f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            statusColor.copy(
                                alpha = when {
                                    isMonitoring -> if (ext.isDark) 0.16f else 0.08f
                                    isOptimizing -> if (ext.isDark) 0.18f else 0.09f
                                    else -> if (ext.isDark) 0.10f else 0.055f
                                },
                            ),
                            Color.Transparent,
                        ),
                        center = centerOffset,
                        radius = glowRadius,
                    ),
                    radius = glowRadius,
                    center = centerOffset,
                )
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        val viewportHeight = maxHeight
        val isTallScreen = viewportHeight >= 600.dp
        val isMediumScreen = viewportHeight >= 520.dp && !isTallScreen

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewportHeight)
                .padding(
                    horizontal = 16.dp,
                    vertical = if (isTallScreen) 14.dp else 8.dp,
                )
                .testTag("dashboard_list"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (isTallScreen || isMediumScreen) {
                Arrangement.SpaceBetween
            } else {
                Arrangement.Top
            },
        ) {
            // 1. TOP GROUP: Minimal Header + Optional Owner Announcement
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Minimal Top Header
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

        // Optional Owner Announcement
        if (appSettings.announcement.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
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
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

            } // end Top Group

            // 2. CENTER HERO GROUP: Status Pill + Subtitle + Scaled Constellation + Caption Capsule
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = if (isTallScreen) 12.dp else 0.dp)
                    .testTag("home_center_hero"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!isTallScreen && !isMediumScreen) {
                    Spacer(modifier = Modifier.height(2.dp))
                }

                // Prominent Status Badge + Network Transport Label
                AnimatedContent(
                    targetState = statusLabel,
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                    label = "status_pill_anim",
                ) { animatedStatus ->
                    StatusPill(
                        text = animatedStatus,
                        color = when (animatedStatus) {
                            "CONNECTED" -> ext.success
                            "OPTIMIZING" -> ext.accentCyan
                            else -> if (isOnline) MaterialTheme.colorScheme.onSurfaceVariant else ext.warning
                        },
                        modifier = Modifier.testTag("optimization_status_pill"),
                    )
                }

                Spacer(modifier = Modifier.height(if (isTallScreen) 8.dp else 4.dp))

                Text(
                    text = when {
                        isOptimizing -> "Optimizing your connection route..."
                        isMonitoring -> "Optimized & Live • ${telemetry.networkInfo.transportLabel}"
                        !isOnline -> "Offline — connect to Wi-Fi or Mobile Data"
                        else -> "${telemetry.networkInfo.transportLabel} Ready • Tap logo to connect"
                    },
                    style = if (isTallScreen) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(if (isTallScreen) 16.dp else 2.dp))

                // CENTERPIECE CONSTELLATION:
                // Download (top-left) & Upload (top-right) small circles
                // Clickable Optimize Logo in center with animated revolving ring
                // Ping (bottom-left), Jitter (bottom-center), Loss (bottom-right) small circles
                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    val containerWidth = min(maxWidth, 388.dp)
                    val canvasHeight = when {
                        isTallScreen -> 392.dp
                        isMediumScreen -> 340.dp
                        else -> 296.dp
                    }
                    val orbSize = when {
                        isTallScreen -> (containerWidth * 0.48f).coerceIn(166.dp, 194.dp)
                        isMediumScreen -> (containerWidth * 0.45f).coerceIn(154.dp, 176.dp)
                        else -> (containerWidth * 0.42f).coerceIn(142.dp, 160.dp)
                    }
                    val topCircleSize = when {
                        isTallScreen -> (containerWidth * 0.22f).coerceIn(74.dp, 86.dp)
                        isMediumScreen -> (containerWidth * 0.21f).coerceIn(68.dp, 78.dp)
                        else -> (containerWidth * 0.20f).coerceIn(64.dp, 72.dp)
                    }
                    val bottomCircleSize = when {
                        isTallScreen -> (containerWidth * 0.21f).coerceIn(70.dp, 82.dp)
                        isMediumScreen -> (containerWidth * 0.20f).coerceIn(64.dp, 74.dp)
                        else -> (containerWidth * 0.19f).coerceIn(60.dp, 68.dp)
                    }
                    val orbCenterY = when {
                        isTallScreen -> 182.dp
                        isMediumScreen -> 160.dp
                        else -> 138.dp
                    }

                    // Symmetric constellation offsets around the centered orb
                    val dlX = -(containerWidth * 0.345f)
                    val dlY = when {
                        isTallScreen -> -124.dp
                        isMediumScreen -> -106.dp
                        else -> -90.dp
                    }
                    val ulX = containerWidth * 0.345f
                    val ulY = dlY

                    val pingX = -(containerWidth * 0.335f)
                    val pingY = when {
                        isTallScreen -> 122.dp
                        isMediumScreen -> 104.dp
                        else -> 90.dp
                    }
                    val jitterX = 0.dp
                    val jitterY = when {
                        isTallScreen -> 154.dp
                        isMediumScreen -> 130.dp
                        else -> 114.dp
                    }
                    val lossX = containerWidth * 0.335f
                    val lossY = pingY

            val ringIdleColor = if (ext.isDark) Color(0xFF283A5E) else Color(0xFFD5E2F5)
            val connectorColor = if (isMonitoring) {
                ext.success.copy(alpha = 0.28f)
            } else if (isOptimizing) {
                ext.accentCyan.copy(alpha = 0.32f)
            } else {
                ringIdleColor.copy(alpha = 0.70f)
            }

            Box(
                modifier = Modifier
                    .width(containerWidth)
                    .height(canvasHeight),
                contentAlignment = Alignment.TopCenter,
            ) {
                // Connecting constellation lines + soft ambient halo behind orb & circles
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 0.dp),
                ) {
                    val center = Offset(size.width / 2f, orbCenterY.toPx())
                    val haloRadius = (orbSize.toPx() * 0.85f)

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                statusColor.copy(alpha = if (isMonitoring || isOptimizing) (if (ext.isDark) 0.24f else 0.14f) else (if (ext.isDark) 0.10f else 0.06f)),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = haloRadius,
                        ),
                        radius = haloRadius,
                        center = center,
                    )

                    // Faint dashed-look orbital guide ring
                    drawCircle(
                        color = connectorColor,
                        radius = orbSize.toPx() * 0.67f,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )

                    // Hairline radial connectors to the 5 circular telemetry badges
                    val targets = listOf(
                        Offset(center.x + dlX.toPx(), center.y + dlY.toPx()),
                        Offset(center.x + ulX.toPx(), center.y + ulY.toPx()),
                        Offset(center.x + pingX.toPx(), center.y + pingY.toPx()),
                        Offset(center.x + jitterX.toPx(), center.y + jitterY.toPx()),
                        Offset(center.x + lossX.toPx(), center.y + lossY.toPx()),
                    )
                    targets.forEach { target ->
                        drawLine(
                            color = connectorColor,
                            start = center,
                            end = target,
                            strokeWidth = 1.25.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // TOP-LEFT: Download Speed Small Circle
                CircularMetricBadge(
                    label = "DOWN",
                    value = formatCompactMbps(telemetry.downloadMbps),
                    unit = "Mbps",
                    accent = ext.accentCyan,
                    icon = Icons.Filled.ArrowDownward,
                    size = topCircleSize,
                    isActive = isMonitoring || isOptimizing,
                    modifier = Modifier
                        .offset(x = dlX, y = orbCenterY + dlY - (topCircleSize / 2))
                        .testTag("circle_download_metric"),
                )

                // TOP-RIGHT: Upload Speed Small Circle
                CircularMetricBadge(
                    label = "UP",
                    value = formatCompactMbps(telemetry.uploadMbps),
                    unit = "Mbps",
                    accent = ext.accentBlue,
                    icon = Icons.Filled.ArrowUpward,
                    size = topCircleSize,
                    isActive = isMonitoring || isOptimizing,
                    modifier = Modifier
                        .offset(x = ulX, y = orbCenterY + ulY - (topCircleSize / 2))
                        .testTag("circle_upload_metric"),
                )

                // CENTER: Clickable Optimize Logo Orb with Revolving Animated Circle
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset(y = orbCenterY - (orbSize / 2))
                        .size(orbSize)
                        .scale(if (isMonitoring || isOptimizing) pulseScale else 1f)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true, color = statusColor),
                        ) {
                            if (isMonitoring || isOptimizing) {
                                onStopOptimization()
                            } else {
                                onStartOptimization()
                            }
                        }
                        .testTag("optimization_power_orb"),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val ringRadius = size.minDimension * 0.455f
                        val ringDiameter = ringRadius * 2f
                        val ringTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)

                        // Expanding pulse wave when optimizing or connected
                        if (isMonitoring || isOptimizing) {
                            val waveAlpha = (1f - radarWave) * 0.55f + 0.08f
                            drawCircle(
                                color = statusColor.copy(alpha = waveAlpha),
                                radius = size.minDimension * 0.49f * radarWave,
                                center = center,
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        }

                        // Soft track ring around the logo
                        drawCircle(
                            color = ringIdleColor.copy(alpha = if (ext.isDark) 0.55f else 0.85f),
                            radius = ringRadius,
                            center = center,
                            style = Stroke(width = 5.dp.toPx()),
                        )

                        // Progress / Completed Ring
                        when {
                            isOptimizing -> {
                                // Revolving gradient arc
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        colors = listOf(
                                            ElectricBlue,
                                            CyanPulse,
                                            EmeraldBright,
                                            VioletGlow,
                                            ElectricBlue,
                                        ),
                                    ),
                                    startAngle = orbitAngle,
                                    sweepAngle = 240f,
                                    useCenter = false,
                                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                                    topLeft = ringTopLeft,
                                    size = Size(ringDiameter, ringDiameter),
                                )
                                // Step completion arc overlay
                                if (animatedRingSweep > 5f) {
                                    drawArc(
                                        color = EmeraldBright.copy(alpha = 0.55f),
                                        startAngle = -90f,
                                        sweepAngle = animatedRingSweep,
                                        useCenter = false,
                                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                                        topLeft = Offset(ringTopLeft.x - 5.dp.toPx(), ringTopLeft.y - 5.dp.toPx()),
                                        size = Size(ringDiameter + 10.dp.toPx(), ringDiameter + 10.dp.toPx()),
                                    )
                                }
                            }
                            isMonitoring -> {
                                // Complete 360° Connected Ring
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        colors = listOf(
                                            EmeraldBright,
                                            CyanPulse,
                                            EmeraldBright,
                                        ),
                                    ),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                                    topLeft = ringTopLeft,
                                    size = Size(ringDiameter, ringDiameter),
                                )
                            }
                            else -> {
                                // Disconnected subtle accent arc indicating clickable logo
                                drawArc(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            ElectricBlue.copy(alpha = 0.45f),
                                            CyanPulse.copy(alpha = 0.45f),
                                        ),
                                    ),
                                    startAngle = -140f,
                                    sweepAngle = 100f,
                                    useCenter = false,
                                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                                    topLeft = ringTopLeft,
                                    size = Size(ringDiameter, ringDiameter),
                                )
                            }
                        }
                    }

                    // Inner elevated clickable medallion with NET FAST emblem & state text
                    Surface(
                        shape = CircleShape,
                        color = if (ext.isDark) Color(0xFF0E1B38) else Color.White,
                        shadowElevation = if (ext.isDark) 4.dp else 10.dp,
                        border = BorderStroke(
                            width = if (isMonitoring || isOptimizing) 1.5.dp else 1.dp,
                            brush = Brush.linearGradient(
                                colors = when {
                                    isMonitoring -> listOf(EmeraldBright, CyanPulse)
                                    isOptimizing -> listOf(ElectricBlue, CyanPulse, VioletGlow)
                                    else -> listOf(ElectricBlue.copy(alpha = 0.40f), CyanPulse.copy(alpha = 0.40f))
                                },
                            ),
                        ),
                        modifier = Modifier.size(orbSize * 0.72f),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(if (isTallScreen) 10.dp else 6.dp),
                        ) {
                            if (isOptimizing) {
                                CircularProgressIndicator(
                                    color = ext.accentCyan,
                                    strokeWidth = if (isTallScreen) 3.5.dp else 3.dp,
                                    modifier = Modifier.size(if (isTallScreen) 38.dp else 30.dp),
                                )
                            } else {
                                ColorfulShieldBoltEmblem(
                                    modifier = Modifier.size(if (isTallScreen) 52.dp else 40.dp),
                                    accentColors = when {
                                        isMonitoring -> listOf(EmeraldBright, CyanPulse, ElectricBlue)
                                        else -> listOf(ElectricBlue, CyanPulse, IndigoAccent, VioletGlow)
                                    },
                                )
                            }
                            Spacer(modifier = Modifier.height(if (isTallScreen) 8.dp else 4.dp))
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = if (isTallScreen) 11.sp else 9.5.sp,
                                    letterSpacing = if (isTallScreen) 0.7.sp else 0.5.sp,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isMonitoring -> ext.success
                                    isOptimizing -> ext.accentCyan
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("orb_state_label"),
                            )
                            Text(
                                text = when {
                                    isOptimizing -> "Please wait"
                                    isMonitoring -> "Tap to stop"
                                    else -> "Tap to start"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = if (isTallScreen) 10.sp else 9.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f),
                                maxLines = 1,
                            )
                        }
                    }
                }

                // BOTTOM-LEFT: Ping Small Circle
                CircularMetricBadge(
                    label = "PING",
                    value = telemetry.pingMs?.let { String.format(Locale.US, "%.0f", it) } ?: "--",
                    unit = "ms",
                    accent = ext.success,
                    size = bottomCircleSize,
                    isActive = telemetry.pingMs != null,
                    modifier = Modifier
                        .offset(x = pingX, y = orbCenterY + pingY - (bottomCircleSize / 2))
                        .testTag("circle_ping_metric"),
                )

                // BOTTOM-CENTER: Jitter Small Circle
                CircularMetricBadge(
                    label = "JITTER",
                    value = telemetry.jitterMs?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
                    unit = "ms",
                    accent = ext.accentIndigo,
                    size = bottomCircleSize,
                    isActive = telemetry.jitterMs != null,
                    modifier = Modifier
                        .offset(x = jitterX, y = orbCenterY + jitterY - (bottomCircleSize / 2))
                        .testTag("circle_jitter_metric"),
                )

                // BOTTOM-RIGHT: Packet Loss Small Circle
                CircularMetricBadge(
                    label = "LOSS",
                    value = telemetry.packetLossPercent?.let { String.format(Locale.US, "%.0f", it) } ?: "--",
                    unit = "%",
                    accent = if ((telemetry.packetLossPercent ?: 0.0) > 2.0) ext.danger else ext.success,
                    size = bottomCircleSize,
                    isActive = telemetry.packetLossPercent != null,
                    modifier = Modifier
                        .offset(x = lossX, y = orbCenterY + lossY - (bottomCircleSize / 2))
                        .testTag("circle_loss_metric"),
                )
            }
        }

                Spacer(modifier = Modifier.height(if (isTallScreen) 18.dp else 4.dp))

                // Dynamic Helper / Step Status Capsule right beneath constellation
                val captionText = when {
                    telemetry.optimizationStepLabel != null -> telemetry.optimizationStepLabel
                    optimizationState is OptimizationSessionState.Monitoring ->
                        "DNS: ${optimizationState.activeDnsLabel} • RX ${optimizationState.rxBytes / 1024} KB"
                    telemetry.errorMessage != null -> telemetry.errorMessage
                    isMonitoring -> "Connection is active & monitored"
                    else -> "Tap the center logo to optimize & connect"
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = if (ext.isDark) 0.14f else 0.08f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.28f)),
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    Text(
                        text = captionText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (telemetry.errorMessage != null && !isMonitoring && !isOptimizing) ext.warning else statusColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(
                            horizontal = if (isTallScreen) 18.dp else 14.dp,
                            vertical = if (isTallScreen) 8.dp else 6.dp,
                        ),
                    )
                }
            } // end Center Hero Group

            // 3. BOTTOM ANCHOR: Boost Report when available, or clean subtle live bar on tall phones
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (isTallScreen) 8.dp else 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AnimatedVisibility(
                    visible = telemetry.latestBoostReport != null,
                    enter = fadeIn(tween(260)) + expandVertically(),
                    exit = fadeOut(tween(180)) + shrinkVertically(),
                ) {
                    telemetry.latestBoostReport?.let { report ->
                        BoostReportSummaryCard(report = report)
                    }
                }

                if (telemetry.latestBoostReport == null && (isTallScreen || isMediumScreen)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (ext.isDark) Color(0xFF0E1B38).copy(alpha = 0.80f) else Color.White.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shadowElevation = if (ext.isDark) 0.dp else 2.dp,
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .testTag("home_bottom_status_strip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isMonitoring) ext.success else if (isOnline) ext.accentBlue else ext.warning),
                            )
                            Text(
                                text = telemetry.networkInfo.transportLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                            Text(
                                text = if (isMonitoring) "Optimized & Monitored" else "Anti-Cheat Safe",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPremiumExpiredDialog) {
        val expiredOnce = welcomeGiftClaimed || userProfile.subscriptionExpiry != null
        AlertDialog(
            onDismissRequest = onDismissPremiumExpiredDialog,
            title = {
                Text(
                    text = if (!welcomeGiftClaimed) "Claim Your 7-Day Free Gift" else "Premium Pass Expired",
                    style = MaterialTheme.typography.headlineMedium,
                )
            },
            text = {
                Column(
                    modifier = Modifier.testTag("premium_expired_dialog"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = if (!welcomeGiftClaimed) {
                            "An active Premium pass is required to start Optimize & Boost. Claim your 7-Day Free Welcome Gift in the Bonus section to unlock everything right away, or contact the owner below."
                        } else if (expiredOnce) {
                            "Your time-limited Premium pass has expired, so optimization cannot connect right now. Contact the owner below to get a new key or activate one inside Premium."
                        } else {
                            "An active Premium pass is required to connect Optimize & Boost. Contact the owner below or activate a key."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = {
                            onDismissPremiumExpiredDialog()
                            onNavigateToBonus()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("expired_dialog_bonus_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.success),
                    ) {
                        Icon(Icons.Filled.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (!welcomeGiftClaimed) "Claim 7-Day Gift (Bonus)" else "Open Bonus Gifts")
                    }
                    OutlinedButton(
                        onClick = {
                            onDismissPremiumExpiredDialog()
                            onNavigateToPremium()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("expired_dialog_activate_key_button"),
                    ) {
                        Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Activate Key (Premium)")
                    }
                    Text(
                        text = "Contact Owner for a New Premium Key:",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.accentBlue,
                    )
                    WhatsAppLogoButton(
                        onClick = {
                            val launched = OwnerContactHelper.launchWhatsApp(
                                context = context,
                                userId = userProfile.userId,
                                selectedPlanLabel = "Renewal / New Key Request",
                            )
                            if (!launched) {
                                onContactUnavailable("WhatsApp is unavailable on this device. Please try Gmail.")
                            }
                            onDismissPremiumExpiredDialog()
                        },
                    )
                    GmailLogoButton(
                        onClick = {
                            val launched = OwnerContactHelper.launchEmail(
                                context = context,
                                userId = userProfile.userId,
                                selectedPlanLabel = "Renewal / New Key Request",
                            )
                            if (!launched) {
                                onContactUnavailable("No email application is installed on this device.")
                            }
                            onDismissPremiumExpiredDialog()
                        },
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismissPremiumExpiredDialog) {
                    Text("Close")
                }
            },
        )
    }
}

@Composable
private fun CircularMetricBadge(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    size: Dp,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val ext = LocalNetFastColors.current
    val isLarge = size >= 74.dp
    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = if (ext.isDark) Color(0xFF101F3E) else Color.White,
        shadowElevation = if (ext.isDark) 3.dp else 6.dp,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) accent.copy(alpha = 0.65f) else ext.cardBorder,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(if (isLarge) 10.5.dp else 9.dp),
                    )
                    Spacer(modifier = Modifier.width(if (isLarge) 2.dp else 1.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (isLarge) 9.sp else 8.sp,
                        letterSpacing = 0.4.sp,
                    ),
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = if (isLarge) 14.5.sp else 12.5.sp,
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (isLarge) 9.sp else 8.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

private fun formatCompactMbps(value: Double): String = when {
    value >= 100.0 -> String.format(Locale.US, "%.0f", value)
    value >= 10.0 -> String.format(Locale.US, "%.1f", value)
    else -> String.format(Locale.US, "%.2f", value)
}

private fun parseOptimizationProgressSweep(stepLabel: String?): Float {
    if (stepLabel == null) return 110f
    return when {
        stepLabel.startsWith("1/3") -> 115f
        stepLabel.startsWith("2/3") -> 235f
        stepLabel.startsWith("3/3") -> 340f
        stepLabel.startsWith("1/") -> 72f
        stepLabel.startsWith("2/") -> 144f
        stepLabel.startsWith("3/") -> 216f
        stepLabel.startsWith("4/") -> 288f
        stepLabel.startsWith("5/") -> 340f
        else -> 180f
    }
}

@Composable
private fun BoostReportSummaryCard(report: OneTapBoostReport) {
    val ext = LocalNetFastColors.current
    Surface(
        shape = MaterialTheme.shapes.large,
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
            val pingLine = "Ping: ${report.beforePingMs?.toInt() ?: "--"} -> ${report.afterPingMs?.toInt() ?: "--"} ms"
            val dlLine = "Down: ${report.beforeDownloadMbps?.let { formatCompactMbps(it) } ?: "--"} -> ${report.afterDownloadMbps?.let { formatCompactMbps(it) } ?: "--"} Mbps"
            Text(text = "$pingLine  •  $dlLine", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            report.appliedActions.forEach { action ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ext.success, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(action, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
