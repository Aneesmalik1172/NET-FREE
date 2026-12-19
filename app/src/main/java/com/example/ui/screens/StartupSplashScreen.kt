package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ColorfulShieldBoltEmblem
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalNetFastColors
import com.example.ui.theme.VioletGlow
import kotlinx.coroutines.delay

private val HeartbeatRedCore = Color(0xFFFF1E42)
private val HeartbeatRedBright = Color(0xFFFF526E)
private val HeartbeatRedGlow = Color(0xFFEF4444)

/**
 * Sleek opening splash screen featuring a glowing red ECG heartbeat line animation
 * synchronized with a subtle double-beat logo pulse for a bold, smooth first impression.
 */
@Composable
fun StartupSplashScreen(
    onFinished: () -> Unit,
    durationMs: Long = 1500L,
) {
    val ext = LocalNetFastColors.current
    val logoScale = remember { Animatable(0.72f) }
    val contentAlpha = remember { Animatable(0f) }
    val heartbeatSweep = remember { Animatable(0f) }

    val infiniteTransition = rememberInfiniteTransition(label = "splash_heartbeat")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit",
    )
    val beatPulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "beat",
    )
    // Authentic subtle double-peak "lub-dub" scale synced with heartbeat line
    val emblemBeatScale = when {
        beatPulse in 0.14f..0.24f -> 1f + ((beatPulse - 0.14f) / 0.10f) * 0.065f
        beatPulse in 0.24f..0.34f -> 1.065f - ((beatPulse - 0.24f) / 0.10f) * 0.065f
        beatPulse in 0.36f..0.44f -> 1f + ((beatPulse - 0.36f) / 0.08f) * 0.035f
        beatPulse in 0.44f..0.52f -> 1.035f - ((beatPulse - 0.44f) / 0.08f) * 0.035f
        else -> 1f
    }

    LaunchedEffect(Unit) {
        logoScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.65f, stiffness = 240f),
        )
    }
    LaunchedEffect(Unit) {
        contentAlpha.animateTo(1f, animationSpec = tween(320))
    }
    LaunchedEffect(durationMs) {
        val sweepDuration = (durationMs * 0.94f).toInt().coerceAtLeast(180)
        heartbeatSweep.animateTo(
            targetValue = 1f,
            animationSpec = tween(sweepDuration, easing = FastOutSlowInEasing),
        )
    }
    LaunchedEffect(durationMs) {
        delay(durationMs)
        onFinished()
    }

    val ecgPath = remember { Path() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (ext.isDark) {
                        listOf(Color(0xFF050A16), Color(0xFF0D1834), Color(0xFF050A16))
                    } else {
                        listOf(Color(0xFFFFFFFF), Color(0xFFFFF5F6), Color(0xFFF3F8FF))
                    }
                )
            )
            .testTag("startup_splash_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .padding(horizontal = 28.dp)
                .alpha(contentAlpha.value),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(168.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseR = size.minDimension * 0.36f

                    // Dual ambient aura: warm heartbeat crimson core + cool electric halo
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                HeartbeatRedGlow.copy(alpha = if (ext.isDark) 0.24f else 0.14f),
                                ElectricBlue.copy(alpha = if (ext.isDark) 0.12f else 0.06f),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = baseR * 1.48f * emblemBeatScale,
                        ),
                        radius = baseR * 1.48f * emblemBeatScale,
                        center = center,
                    )

                    // Thin crisp outer heartbeat pulse ring
                    drawCircle(
                        color = HeartbeatRedCore.copy(alpha = (1f - beatPulse) * 0.32f + 0.05f),
                        radius = baseR * (1.16f + beatPulse * 0.34f),
                        center = center,
                        style = Stroke(width = 1.6.dp.toPx()),
                    )

                    // Orbiting energy arc
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                HeartbeatRedCore,
                                HeartbeatRedBright,
                                ElectricBlue,
                                CyanPulse,
                                HeartbeatRedCore,
                            ),
                        ),
                        startAngle = orbitAngle,
                        sweepAngle = 230f,
                        useCenter = false,
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = if (ext.isDark) Color(0xFF0E1B38) else Color.White,
                    shadowElevation = if (ext.isDark) 6.dp else 14.dp,
                    modifier = Modifier
                        .size(102.dp)
                        .scale(logoScale.value * emblemBeatScale),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ColorfulShieldBoltEmblem(
                            modifier = Modifier.size(62.dp),
                            accentColors = listOf(ElectricBlue, CyanPulse, VioletGlow, HeartbeatRedBright),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "NET ",
                    style = MaterialTheme.typography.displayLarge.copy(letterSpacing = 0.8.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "FAST",
                    style = MaterialTheme.typography.displayLarge.copy(letterSpacing = 0.8.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = ext.accentBlue,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Internet Speed Optimizer",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
            )

            Spacer(modifier = Modifier.height(22.dp))

            // RED ECG / HEARTBEAT LINE ANIMATION
            Canvas(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .height(58.dp)
                    .testTag("splash_heartbeat_line"),
            ) {
                val w = size.width
                val h = size.height
                val midY = h * 0.56f
                val amp = h * 0.44f

                // Build authentic repeating double-beat P-Q-R-S-T ECG waveform
                ecgPath.reset()
                ecgPath.moveTo(0f, midY)
                // First quiet baseline
                ecgPath.lineTo(w * 0.14f, midY)
                // P wave (small upward curve)
                ecgPath.quadraticTo(w * 0.175f, midY - amp * 0.18f, w * 0.21f, midY)
                ecgPath.lineTo(w * 0.255f, midY)
                // Q dip
                ecgPath.lineTo(w * 0.285f, midY + amp * 0.24f)
                // R spike (tall crisp heartbeat peak!)
                ecgPath.lineTo(w * 0.33f, midY - amp * 0.98f)
                // S dip
                ecgPath.lineTo(w * 0.375f, midY + amp * 0.48f)
                // Recovery back to baseline
                ecgPath.lineTo(w * 0.41f, midY)
                // T wave
                ecgPath.quadraticTo(w * 0.455f, midY - amp * 0.30f, w * 0.50f, midY)
                // Mid quiet baseline
                ecgPath.lineTo(w * 0.60f, midY)
                // Second smaller heartbeat echo (P-Q-R-S-T)
                ecgPath.quadraticTo(w * 0.63f, midY - amp * 0.14f, w * 0.66f, midY)
                ecgPath.lineTo(w * 0.70f, midY)
                ecgPath.lineTo(w * 0.725f, midY + amp * 0.20f)
                ecgPath.lineTo(w * 0.765f, midY - amp * 0.80f)
                ecgPath.lineTo(w * 0.805f, midY + amp * 0.36f)
                ecgPath.lineTo(w * 0.835f, midY)
                ecgPath.quadraticTo(w * 0.875f, midY - amp * 0.22f, w * 0.915f, midY)
                ecgPath.lineTo(w, midY)

                // Faint background ECG guide track
                drawPath(
                    path = ecgPath,
                    color = HeartbeatRedCore.copy(alpha = if (ext.isDark) 0.20f else 0.15f),
                    style = Stroke(
                        width = 1.8.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                // Animated red glowing ECG reveal swept cleanly left-to-right
                val sweepX = (w * heartbeatSweep.value).coerceIn(0f, w)
                if (sweepX > 2f) {
                    clipRect(left = 0f, top = 0f, right = sweepX, bottom = h) {
                        // Soft outer neon crimson glow stroke
                        drawPath(
                            path = ecgPath,
                            color = HeartbeatRedGlow.copy(alpha = if (ext.isDark) 0.42f else 0.28f),
                            style = Stroke(
                                width = 7.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                        // Sharp bright red heartbeat trace
                        drawPath(
                            path = ecgPath,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    HeartbeatRedCore.copy(alpha = 0.35f),
                                    HeartbeatRedCore,
                                    HeartbeatRedBright,
                                ),
                                startX = 0f,
                                endX = sweepX.coerceAtLeast(1f),
                            ),
                            style = Stroke(
                                width = 2.8.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }

                    // Leading-edge pulsing dot following the exact ECG Y coordinate
                    val headY = sampleEcgY(heartbeatSweep.value, midY, amp)
                    drawCircle(
                        color = HeartbeatRedGlow.copy(alpha = 0.38f),
                        radius = 8.dp.toPx(),
                        center = Offset(sweepX, headY),
                    )
                    drawCircle(
                        color = HeartbeatRedCore,
                        radius = 4.2.dp.toPx(),
                        center = Offset(sweepX, headY),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 1.9.dp.toPx(),
                        center = Offset(sweepX, headY),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Powering Your Connection Pulse...",
                style = MaterialTheme.typography.labelMedium,
                color = HeartbeatRedCore,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Text(
            text = "NET FAST • by ANEES MALIK",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 30.dp),
        )
    }
}

/**
 * Computes the matching Y position along the ECG waveform so the glowing pulse dot rides the trace smoothly.
 */
private fun sampleEcgY(t: Float, midY: Float, amp: Float): Float {
    val x = t.coerceIn(0f, 1f)
    fun lerp(a: Float, b: Float, u: Float): Float = a + (b - a) * u
    return when {
        x < 0.14f -> midY
        x < 0.21f -> {
            val u = (x - 0.14f) / 0.07f
            midY - amp * 0.18f * (4f * u * (1f - u))
        }
        x < 0.255f -> midY
        x < 0.285f -> lerp(midY, midY + amp * 0.24f, (x - 0.255f) / 0.03f)
        x < 0.33f -> lerp(midY + amp * 0.24f, midY - amp * 0.98f, (x - 0.285f) / 0.045f)
        x < 0.375f -> lerp(midY - amp * 0.98f, midY + amp * 0.48f, (x - 0.33f) / 0.045f)
        x < 0.41f -> lerp(midY + amp * 0.48f, midY, (x - 0.375f) / 0.035f)
        x < 0.50f -> {
            val u = (x - 0.41f) / 0.09f
            midY - amp * 0.30f * (4f * u * (1f - u))
        }
        x < 0.60f -> midY
        x < 0.66f -> {
            val u = (x - 0.60f) / 0.06f
            midY - amp * 0.14f * (4f * u * (1f - u))
        }
        x < 0.70f -> midY
        x < 0.725f -> lerp(midY, midY + amp * 0.20f, (x - 0.70f) / 0.025f)
        x < 0.765f -> lerp(midY + amp * 0.20f, midY - amp * 0.80f, (x - 0.725f) / 0.04f)
        x < 0.805f -> lerp(midY - amp * 0.80f, midY + amp * 0.36f, (x - 0.765f) / 0.04f)
        x < 0.835f -> lerp(midY + amp * 0.36f, midY, (x - 0.805f) / 0.03f)
        x < 0.915f -> {
            val u = (x - 0.835f) / 0.08f
            midY - amp * 0.22f * (4f * u * (1f - u))
        }
        else -> midY
    }
}
