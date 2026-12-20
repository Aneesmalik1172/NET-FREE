package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.BonusPlatform
import com.example.model.BonusTaskItem
import com.example.model.UserProfile
import com.example.security.LocalVaultStore
import com.example.ui.components.GlassNavyCard
import com.example.ui.components.StaggeredCardEntrance
import com.example.ui.components.StatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNetFastColors
import kotlinx.coroutines.delay

@Composable
fun BonusScreen(
    userProfile: UserProfile,
    bonusTasks: List<BonusTaskItem>,
    visitedTaskIds: Set<String>,
    claimedTaskIds: Set<String>,
    visitedTaskTimestamps: Map<String, Long> = emptyMap(),
    claimDelayMs: Long = LocalVaultStore.BONUS_CLAIM_DELAY_MS,
    welcomeGiftClaimed: Boolean = false,
    onClaimWelcomeGift: () -> Unit = {},
    onVisitTask: (BonusTaskItem) -> Unit,
    onClaimTask: (BonusTaskItem) -> Unit,
    onKeyCopied: () -> Unit,
    onLinkUnavailable: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNetFastColors.current
    val context = LocalContext.current

    val totalRewards = bonusTasks.size + 1
    val claimedCount = (if (welcomeGiftClaimed) 1 else 0) + bonusTasks.count { it.id in claimedTaskIds }
    val totalAvailableDays = (if (!welcomeGiftClaimed) 1 else 0) +
        bonusTasks.filter { it.id !in claimedTaskIds }.sumOf { it.durationDays.coerceAtLeast(0) }
    val completionFraction = if (totalRewards > 0) (claimedCount.toFloat() / totalRewards.toFloat()).coerceIn(0f, 1f) else 0f

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 640.dp)
            .testTag("bonus_tasks_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Polished Hero Banner with Rewards Summary
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, ext.accentBlue.copy(alpha = 0.28f)),
                tonalElevation = 2.dp,
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    ext.accentBlue.copy(alpha = 0.16f),
                                    ext.accentCyan.copy(alpha = 0.10f),
                                    ext.cardBackground,
                                ),
                            ),
                        )
                        .padding(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(ext.accentBlue, ext.accentCyan),
                                            ),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CardGiftcard,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Bonus Rewards",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (totalAvailableDays > 0) {
                                            "Up to $totalAvailableDays free ${if (totalAvailableDays == 1) "day" else "days"} waiting"
                                        } else {
                                            "All rewards unlocked!"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.accentBlue,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            StatusPill(
                                text = if (userProfile.isCurrentlyPremium) "PRO ACTIVE" else "FREE TIER",
                                color = if (userProfile.isCurrentlyPremium) ext.success else ext.accentBlue,
                            )
                        }

                        Text(
                            text = "Subscribe, follow, or join our channels below — then come back to unlock your free Premium days.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        // Progress overview strip
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Rewards Progress",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "$claimedCount / $totalRewards Claimed",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = if (claimedCount == totalRewards) ext.success else ext.accentBlue,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { completionFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = if (claimedCount == totalRewards) ext.success else ext.accentBlue,
                                trackColor = ext.accentBlue.copy(alpha = 0.14f),
                            )
                        }

                        // Simple 3-step visual strip (no mention of timers or seconds)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BonusStepPill(
                                step = "1",
                                label = "Open Link",
                                accent = ext.accentBlue,
                                modifier = Modifier.weight(1f),
                            )
                            BonusStepPill(
                                step = "2",
                                label = "Follow / Join",
                                accent = ext.accentCyan,
                                modifier = Modifier.weight(1f),
                            )
                            BonusStepPill(
                                step = "3",
                                label = "Return & Claim",
                                accent = ext.success,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // 1-Day Free Premium Welcome Gift Card (once per device)
        item(key = "welcome_gift_card") {
            val giftAccent = if (welcomeGiftClaimed) ext.success else ext.warning
            Surface(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(
                    width = if (welcomeGiftClaimed) 1.dp else 1.5.dp,
                    color = giftAccent.copy(alpha = if (welcomeGiftClaimed) 0.45f else 0.7f),
                ),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bonus_welcome_gift_card"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    giftAccent.copy(alpha = 0.14f),
                                    ext.cardBackground,
                                ),
                            ),
                        )
                        .padding(16.dp),
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(giftAccent.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (welcomeGiftClaimed) Icons.Filled.CheckCircle else Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = giftAccent,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                StatusPill(
                                    text = if (welcomeGiftClaimed) "GIFT CLAIMED" else "WELCOME GIFT",
                                    color = giftAccent,
                                )
                            }
                            StatusPill(
                                text = if (welcomeGiftClaimed) "DONE" else "+1 DAY FREE",
                                color = if (welcomeGiftClaimed) ext.success else ext.accentBlue,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (welcomeGiftClaimed) {
                                "1-Day Free Gift Claimed"
                            } else {
                                "Claim Your 1 Day Free Premium"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (welcomeGiftClaimed) {
                                "You already claimed your welcome gift on this device. Complete the community tasks below for more free days."
                            } else {
                                "Enjoy 1 full day of NET FAST Premium for free — unlock Optimize, Speed Diagnostics, and Gaming Mode instantly."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!welcomeGiftClaimed) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onClaimWelcomeGift,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("bonus_claim_welcome_gift_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.success),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CardGiftcard,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "CLAIM 1-DAY FREE GIFT",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section Label before social tasks
        if (bonusTasks.isNotEmpty()) {
            item(key = "bonus_tasks_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "COMMUNITY TASKS",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ext.accentBlue,
                    )
                    Text(
                        text = "${bonusTasks.count { it.id !in claimedTaskIds }} left",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (bonusTasks.isEmpty()) {
            item {
                GlassNavyCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CardGiftcard,
                            contentDescription = null,
                            tint = ext.accentBlue.copy(alpha = 0.7f),
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No Bonus Tasks Available",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Check back later for new free bonus tasks.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            itemsIndexed(bonusTasks, key = { idx, item -> item.id.ifBlank { "task_$idx" } }) { index, task ->
                BonusTaskCard(
                    index = index,
                    task = task,
                    isVisited = task.id in visitedTaskIds,
                    isClaimed = task.id in claimedTaskIds,
                    visitedAtMs = visitedTaskTimestamps[task.id],
                    claimDelayMs = claimDelayMs,
                    onVisitTask = {
                        val launched = runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(task.url)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }.isSuccess
                        onVisitTask(task)
                        if (!launched) {
                            onLinkUnavailable("Could not open link directly. Open it in your browser and come back to unlock your bonus.")
                        }
                    },
                    onClaimTask = { onClaimTask(task) },
                    onCopyKey = {
                        copyToClipboard(context, "NET FAST Bonus Key", task.rewardKey)
                        onKeyCopied()
                    },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun BonusStepPill(
    step: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(accent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = step,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BonusTaskCard(
    index: Int,
    task: BonusTaskItem,
    isVisited: Boolean,
    isClaimed: Boolean,
    visitedAtMs: Long?,
    claimDelayMs: Long,
    onVisitTask: () -> Unit,
    onClaimTask: () -> Unit,
    onCopyKey: () -> Unit,
) {
    val ext = LocalNetFastColors.current
    val platform = task.resolvedPlatform
    val platformColor = platformAccentColor(platform, ext.accentBlue, ext.accentCyan, ext.success)
    val platformIcon = platformIcon(platform)
    val dayLabel = if (task.durationDays == 1) "1 Day Free" else "${task.durationDays} Days Free"

    // Silent background unlock delay (no timer numbers or countdown shown to users)
    var nowMs by remember(visitedAtMs, isVisited, isClaimed) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    val elapsedMs = when {
        !isVisited -> 0L
        visitedAtMs == null || visitedAtMs <= 0L -> claimDelayMs
        else -> (nowMs - visitedAtMs).coerceAtLeast(0L)
    }
    val isClaimUnlocked = isVisited && elapsedMs >= claimDelayMs

    LaunchedEffect(isVisited, isClaimed, visitedAtMs, claimDelayMs) {
        if (isVisited && !isClaimed && visitedAtMs != null && visitedAtMs > 0L) {
            while (System.currentTimeMillis() - visitedAtMs < claimDelayMs) {
                nowMs = System.currentTimeMillis()
                delay(250L)
            }
            nowMs = System.currentTimeMillis()
        }
    }

    StaggeredCardEntrance(index = index) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ext.cardBackground,
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    isClaimed -> ext.success.copy(alpha = 0.45f)
                    isClaimUnlocked -> ext.success.copy(alpha = 0.65f)
                    else -> platformColor.copy(alpha = 0.28f)
                },
            ),
            tonalElevation = if (isClaimed) 0.dp else 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(platformColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = platformIcon,
                                contentDescription = platform.displayName,
                                tint = platformColor,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Column {
                            Text(
                                text = task.title.ifBlank { platform.defaultTaskTitle },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = platform.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = platformColor,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    StatusPill(
                        text = if (isClaimed) "CLAIMED" else "+${dayLabel.uppercase()}",
                        color = if (isClaimed) ext.success else platformColor,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = when {
                        isClaimed -> "Completed! Your free bonus days have been added to your Premium pass."
                        isClaimUnlocked -> "Bonus ready! Tap below to unlock $dayLabel on your device."
                        isVisited -> platformReturnInstruction(platform)
                        else -> platformActionInstruction(platform)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (!isClaimed) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onVisitTask,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("bonus_open_task_${task.id}"),
                        colors = ButtonDefaults.buttonColors(containerColor = platformColor),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isVisited) {
                                "OPEN ${platform.displayName.uppercase()} AGAIN"
                            } else {
                                platformCtaLabel(platform)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // Subtle checking state while internal verification completes — NO timer or countdown shown
                AnimatedVisibility(
                    visible = isVisited && !isClaimed && !isClaimUnlocked,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = platformColor.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, platformColor.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .testTag("bonus_verifying_${task.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = platformColor,
                            )
                            Text(
                                text = "Complete the task and return here to unlock your bonus...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                // Revealed smoothly after internal unlock completes (or once claimed)
                AnimatedVisibility(
                    visible = isClaimUnlocked || isClaimed,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.accentBlue.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, ext.accentBlue.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Key,
                                        contentDescription = null,
                                        tint = ext.accentBlue,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "BONUS REWARD KEY",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.accentCyan,
                                        )
                                        Text(
                                            text = task.rewardKey,
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = onCopyKey,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy key", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Copy")
                                }
                            }
                        }

                        if (!isClaimed) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = onClaimTask,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("bonus_claim_task_${task.id}"),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.success),
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "CLAIM & UNLOCK ($dayLabel)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun platformActionInstruction(platform: BonusPlatform): String = when (platform) {
    BonusPlatform.YOUTUBE -> "Subscribe to our YouTube channel, then come back here to unlock your free bonus."
    BonusPlatform.TELEGRAM -> "Follow our Telegram channel, then come back here to unlock your free bonus."
    BonusPlatform.WHATSAPP -> "Join our WhatsApp group, then come back here to unlock your free bonus."
    BonusPlatform.WEBSITE -> "Visit our website, then come back here to unlock your free bonus."
    BonusPlatform.FACEBOOK -> "Follow our Facebook page, then come back here to unlock your free bonus."
    BonusPlatform.TIKTOK -> "Follow our TikTok page, then come back here to unlock your free bonus."
    BonusPlatform.INSTAGRAM -> "Follow our Instagram page, then come back here to unlock your free bonus."
    BonusPlatform.OTHER -> "Complete this task and come back here to unlock your free bonus."
}

private fun platformReturnInstruction(platform: BonusPlatform): String = when (platform) {
    BonusPlatform.YOUTUBE -> "Finish subscribing on YouTube and return to unlock your bonus."
    BonusPlatform.TELEGRAM -> "Finish following on Telegram and return to unlock your bonus."
    BonusPlatform.WHATSAPP -> "Finish joining our WhatsApp group and return to unlock your bonus."
    BonusPlatform.WEBSITE -> "Finish exploring our website and return to unlock your bonus."
    else -> "Finish the task on ${platform.displayName} and return to unlock your bonus."
}

private fun platformCtaLabel(platform: BonusPlatform): String = when (platform) {
    BonusPlatform.YOUTUBE -> "SUBSCRIBE ON YOUTUBE"
    BonusPlatform.TELEGRAM -> "FOLLOW ON TELEGRAM"
    BonusPlatform.WHATSAPP -> "JOIN WHATSAPP GROUP"
    BonusPlatform.WEBSITE -> "VISIT WEBSITE"
    BonusPlatform.FACEBOOK -> "FOLLOW ON FACEBOOK"
    BonusPlatform.TIKTOK -> "FOLLOW ON TIKTOK"
    BonusPlatform.INSTAGRAM -> "FOLLOW ON INSTAGRAM"
    BonusPlatform.OTHER -> "OPEN & UNLOCK"
}

private fun platformIcon(platform: BonusPlatform): ImageVector = when (platform) {
    BonusPlatform.YOUTUBE -> Icons.Filled.PlayCircle
    BonusPlatform.TELEGRAM -> Icons.AutoMirrored.Filled.Send
    BonusPlatform.WHATSAPP -> Icons.Filled.Share
    BonusPlatform.WEBSITE -> Icons.Filled.Language
    BonusPlatform.FACEBOOK -> Icons.Filled.ThumbUp
    BonusPlatform.TIKTOK -> Icons.Filled.PlayCircle
    BonusPlatform.INSTAGRAM -> Icons.Filled.Share
    BonusPlatform.OTHER -> Icons.Filled.Public
}

private fun platformAccentColor(
    platform: BonusPlatform,
    accentBlue: Color,
    accentCyan: Color,
    successGreen: Color,
): Color = when (platform) {
    BonusPlatform.YOUTUBE -> Color(0xFFD32F2F)
    BonusPlatform.TELEGRAM -> Color(0xFF0088CC)
    BonusPlatform.WHATSAPP -> successGreen
    BonusPlatform.WEBSITE -> accentBlue
    BonusPlatform.FACEBOOK -> Color(0xFF1877F2)
    BonusPlatform.TIKTOK -> accentCyan
    BonusPlatform.INSTAGRAM -> Color(0xFFC13584)
    BonusPlatform.OTHER -> accentBlue
}
