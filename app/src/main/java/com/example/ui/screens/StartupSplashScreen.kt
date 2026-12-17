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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.ColorfulShieldBoltEmblem
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.IndigoAccent
import com.example.ui.theme.LocalNetFastColors
import com.example.ui.theme.VioletGlow
import kotlinx.coroutines.delay

/**
 * Beautiful 3-second startup animation introducing NET FAST with colorful pulse rings,
 * orbiting sweep ring, and smooth progress reveal before entering the Home Dashboard.
 */
@Composable
fun StartupSplashScreen(
    onFinished: () -> Unit,
    durationMs: Long = 3000L,
) {
    val ext = LocalNetFastColors.current
    val logoScale = remember { Animatable(0.65f) }
    val contentAlpha = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }

    val infiniteTransition = rememberInfiniteTransition(label = "splash_orbit")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep",
    )
    val outerWave by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "wave",
    )

    LaunchedEffect(Unit) {
        logoScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.62f, stiffness = 220f),
        )
    }
    LaunchedEffect(Unit) {
        contentAlpha.animateTo(1f, animationSpec = tween(550))
    }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, animationSpec = tween(durationMs.toInt(), easing = LinearEasing))
    }
    LaunchedEffect(Unit) {
        delay(durationMs)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (ext.isDark) {
                        listOf(Color(0xFF060B18), Color(0xFF0C1A3A), Color(0xFF060B18))
                    } else {
                        listOf(Color(0xFFFFFFFF), Color(0xFFF0F6FF), Color(0xFFFFFFFF))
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
                .padding(horizontal = 32.dp)
                .alpha(contentAlpha.value),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(180.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseR = size.minDimension * 0.36f

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ElectricBlue.copy(alpha = if (ext.isDark) 0.25f else 0.14f),
                                CyanPulse.copy(alpha = 0.08f),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = baseR * 1.45f * outerWave,
                        ),
                        radius = baseR * 1.45f * outerWave,
                        center = center,
                    )

                    drawCircle(
                        color = ext.accentBlue.copy(alpha = 0.16f),
                        radius = baseR * 1.24f * outerWave,
                        center = center,
                        style = Stroke(width = 2.dp.toPx()),
                    )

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
                        startAngle = sweepAngle,
                        sweepAngle = 250f,
                        useCenter = false,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = ext.cardBackground,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .size(106.dp)
                        .scale(logoScale.value),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ColorfulShieldBoltEmblem(modifier = Modifier.size(64.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "NET ",
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "FAST",
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold,
                    color = ext.accentBlue,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Internet Speed Optimizer",
                style = MaterialTheme.typography.titleMedium,
                color = ext.accentBlue,
                fontWeight = FontWeight.SemiBold,
            )

            Spacer(modifier = Modifier.height(28.dp))

            LinearProgressIndicator(
                progress = { progress.value },
                modifier = Modifier
                    .width(160.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50)),
                color = ext.accentBlue,
                trackColor = ext.cardBorder,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Initializing Network Diagnostics...",
                style = MaterialTheme.typography.labelMedium,
                color = ext.accentCyan,
            )
        }

        Text(
            text = "NET FAST • by ANEES MALIK",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
        )
    }
}
