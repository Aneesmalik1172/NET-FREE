package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.UserProfile
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNetFastColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class PremiumTimeRemaining(
    val years: Int,
    val months: Int,
    val days: Int,
    val hours: Int,
    val minutes: Int,
    val seconds: Int,
    val isExpired: Boolean,
) {
    fun formatCompact(): String {
        if (isExpired) return "Expired"
        val parts = mutableListOf<String>()
        if (years > 0) parts.add("${years}y")
        if (months > 0) parts.add("${months}mo")
        if (days > 0 || parts.isNotEmpty()) parts.add("${days}d")
        parts.add(String.format(Locale.US, "%02dh %02dm %02ds", hours, minutes, seconds))
        return parts.joinToString(" ")
    }

    fun formatShortPill(): String {
        if (isExpired) return "Expired"
        return when {
            years > 0 -> "${years}y ${months}mo ${days}d"
            months > 0 -> "${months}mo ${days}d ${hours}h"
            days > 0 -> "${days}d ${hours}h ${minutes}m"
            else -> String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        }
    }
}

/**
 * Pure calendar-accurate countdown calculator compatible with Android minSdk 24+.
 */
fun calculatePremiumTimeRemaining(
    expiryMs: Long,
    nowMs: Long = System.currentTimeMillis(),
): PremiumTimeRemaining {
    if (expiryMs <= nowMs) {
        return PremiumTimeRemaining(0, 0, 0, 0, 0, 0, isExpired = true)
    }

    val start = Calendar.getInstance().apply { timeInMillis = nowMs }
    val end = Calendar.getInstance().apply { timeInMillis = expiryMs }

    var years = end.get(Calendar.YEAR) - start.get(Calendar.YEAR)
    var probe = (start.clone() as Calendar).apply { add(Calendar.YEAR, years) }
    if (probe.after(end)) {
        years--
        probe = (start.clone() as Calendar).apply { add(Calendar.YEAR, years) }
    }

    var months = (end.get(Calendar.YEAR) - probe.get(Calendar.YEAR)) * 12 +
        (end.get(Calendar.MONTH) - probe.get(Calendar.MONTH))
    var probeMonth = (probe.clone() as Calendar).apply { add(Calendar.MONTH, months) }
    if (probeMonth.after(end)) {
        months--
        probeMonth = (probe.clone() as Calendar).apply { add(Calendar.MONTH, months) }
    }

    val remainingMs = (end.timeInMillis - probeMonth.timeInMillis).coerceAtLeast(0L)
    val totalSeconds = remainingMs / 1000L
    val days = (totalSeconds / 86_400L).toInt()
    val hours = ((totalSeconds % 86_400L) / 3_600L).toInt()
    val minutes = ((totalSeconds % 3_600L) / 60L).toInt()
    val seconds = (totalSeconds % 60L).toInt()

    return PremiumTimeRemaining(
        years = years.coerceAtLeast(0),
        months = months.coerceAtLeast(0),
        days = days.coerceAtLeast(0),
        hours = hours.coerceAtLeast(0),
        minutes = minutes.coerceAtLeast(0),
        seconds = seconds.coerceAtLeast(0),
        isExpired = false,
    )
}

@Composable
fun rememberLiveNowMs(expiryMs: Long?): Long {
    var nowMs by remember(expiryMs) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(expiryMs) {
        if (expiryMs != null && expiryMs > System.currentTimeMillis()) {
            while (true) {
                delay(1000L)
                val current = System.currentTimeMillis()
                nowMs = current
                if (current >= expiryMs) break
            }
        }
    }
    return nowMs
}

@Composable
fun PremiumTimerButton(
    userProfile: UserProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "premium_timer_button",
) {
    val ext = LocalNetFastColors.current
    val expiryMs = userProfile.subscriptionExpiry?.toDate()?.time
    val nowMs = rememberLiveNowMs(expiryMs)
    val isActive = userProfile.isCurrentlyPremium && expiryMs != null && expiryMs > nowMs
    val remaining = if (expiryMs != null) calculatePremiumTimeRemaining(expiryMs, nowMs) else null
    val tint = if (isActive) ext.success else ext.warning
    val label = when {
        isActive && remaining != null -> remaining.formatShortPill()
        expiryMs != null -> "Expired"
        else -> "Timer"
    }

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(50),
        color = tint.copy(alpha = if (ext.isDark) 0.18f else 0.11f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.50f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Timer,
                contentDescription = "Premium countdown timer",
                tint = tint,
                modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun PremiumLiveTimerCard(
    userProfile: UserProfile,
    onOpenDetails: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    testTag: String = "premium_live_timer_card",
) {
    val ext = LocalNetFastColors.current
    val expiryMs = userProfile.subscriptionExpiry?.toDate()?.time
    val nowMs = rememberLiveNowMs(expiryMs)
    val remaining = if (expiryMs != null) calculatePremiumTimeRemaining(expiryMs, nowMs) else null
    val isActive = userProfile.isCurrentlyPremium && remaining != null && !remaining.isExpired

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onOpenDetails != null) Modifier.clickable(onClick = onOpenDetails) else Modifier
            )
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        color = if (isActive) {
            ext.success.copy(alpha = if (ext.isDark) 0.14f else 0.08f)
        } else {
            ext.warning.copy(alpha = if (ext.isDark) 0.12f else 0.08f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) ext.success.copy(alpha = 0.45f) else ext.warning.copy(alpha = 0.45f),
        ),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = null,
                        tint = if (isActive) ext.success else ext.warning,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PREMIUM TIME REMAINING",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isActive) ext.success else ext.warning,
                    )
                }
                if (isActive && expiryMs != null) {
                    Text(
                        text = SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date(expiryMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (isActive && remaining != null) {
                PremiumTimeBreakdownGrid(remaining = remaining)
            } else {
                Text(
                    text = if (expiryMs != null) {
                        "Your Premium pass has expired. Claim your 1-day gift (if available) or activate a key to unlock."
                    } else {
                        "No active Premium timer yet. Claim your 1-Day Free Gift in Bonus or enter an activation key."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun PremiumTimeBreakdownGrid(
    remaining: PremiumTimeRemaining,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNetFastColors.current
    val items = listOf(
        "YRS" to remaining.years,
        "MOS" to remaining.months,
        "DAYS" to remaining.days,
        "HRS" to remaining.hours,
        "MIN" to remaining.minutes,
        "SEC" to remaining.seconds,
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        items.forEach { (unit, value) ->
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                color = ext.cardBackground,
                border = BorderStroke(1.dp, ext.cardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = String.format(Locale.US, "%02d", value),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        fontWeight = FontWeight.Bold,
                        color = ext.accentBlue,
                        maxLines = 1,
                    )
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun PremiumTimerDialog(
    userProfile: UserProfile,
    onDismiss: () -> Unit,
    onGoToBonus: (() -> Unit)? = null,
    onGoToPremium: (() -> Unit)? = null,
) {
    val ext = LocalNetFastColors.current
    val expiryMs = userProfile.subscriptionExpiry?.toDate()?.time
    val nowMs = rememberLiveNowMs(expiryMs)
    val remaining = if (expiryMs != null) calculatePremiumTimeRemaining(expiryMs, nowMs) else null
    val isActive = userProfile.isCurrentlyPremium && remaining != null && !remaining.isExpired

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Timer,
                    contentDescription = null,
                    tint = if (isActive) ext.success else ext.warning,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Premium Timer", style = MaterialTheme.typography.headlineMedium)
            }
        },
        text = {
            Column(
                modifier = Modifier.testTag("premium_timer_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Plan: ${userProfile.resolvedPlan.displayName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    StatusPill(
                        text = if (isActive) "ACTIVE" else if (expiryMs != null) "EXPIRED" else "FREE",
                        color = if (isActive) ext.success else ext.warning,
                    )
                }
                if (isActive && remaining != null && expiryMs != null) {
                    PremiumTimeBreakdownGrid(remaining = remaining)
                    Text(
                        text = "Remaining: ${remaining.formatCompact()}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = ext.accentBlue,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Expires on: ${SimpleDateFormat("MMM dd, yyyy • HH:mm:ss", Locale.US).format(Date(expiryMs))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = if (expiryMs != null) {
                            "Your Premium subscription expired on ${SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(Date(expiryMs))}."
                        } else {
                            "You do not have an active time-limited Premium pass yet."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!isActive && onGoToBonus != null) {
                    Button(
                        onClick = {
                            onDismiss()
                            onGoToBonus()
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.success),
                    ) {
                        Icon(Icons.Filled.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Bonus Gifts")
                    }
                }
                if (!isActive && onGoToPremium != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onGoToPremium()
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Activate Premium Key")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
