package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BonusPlatform
import com.example.model.BonusTaskItem
import com.example.model.UserProfile
import com.example.ui.components.GlassNavyCard
import com.example.ui.components.StaggeredCardEntrance
import com.example.ui.components.StatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNetFastColors

@Composable
fun BonusScreen(
    userProfile: UserProfile,
    bonusTasks: List<BonusTaskItem>,
    visitedTaskIds: Set<String>,
    claimedTaskIds: Set<String>,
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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 640.dp)
            .testTag("bonus_tasks_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassNavyCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CardGiftcard,
                            contentDescription = null,
                            tint = ext.accentBlue,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Free Bonus Keys",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    StatusPill(
                        text = if (userProfile.isCurrentlyPremium) "PREMIUM ACTIVE" else "FREE TIER",
                        color = if (userProfile.isCurrentlyPremium) ext.success else ext.accentBlue,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Claim your 7-day welcome gift below and complete easy social tasks to unlock free time-limited NET FAST Premium.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 7-Day Free Premium Welcome Gift Card (available once per device/install for all users)
        item(key = "welcome_gift_card") {
            GlassNavyCard(
                highlightBorder = !welcomeGiftClaimed,
                modifier = Modifier.testTag("bonus_welcome_gift_card"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "🎁",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPill(
                            text = "NEW USER GIFT",
                            color = if (welcomeGiftClaimed) ext.success else ext.warning,
                        )
                    }
                    StatusPill(
                        text = if (welcomeGiftClaimed) "CLAIMED" else "7 DAYS FREE",
                        color = if (welcomeGiftClaimed) ext.success else ext.accentBlue,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (welcomeGiftClaimed) {
                        "7-Day Free Welcome Gift Claimed"
                    } else {
                        "Welcome! Claim 7 Days Free Premium"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (welcomeGiftClaimed) {
                        "You already claimed your 7-day starter gift on this device. Complete any owner bonus tasks below to unlock extra free days."
                    } else {
                        "Every new NET FAST user gets 7 full days of Premium free! Claim now to unlock Optimize & Boost, Speed Diagnostics, and Gaming Mode."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!welcomeGiftClaimed) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onClaimWelcomeGift,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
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
                            text = "CLAIM 7-DAY FREE GIFT",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        if (bonusTasks.isEmpty()) {
            item {
                GlassNavyCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CardGiftcard,
                            contentDescription = null,
                            tint = ext.accentBlue.copy(alpha = 0.7f),
                            modifier = Modifier.size(38.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No Bonus Tasks Available Yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "When the owner adds a YouTube, Facebook, TikTok, Instagram, or WhatsApp task, it will appear here automatically for all users.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            itemsIndexed(bonusTasks, key = { idx, item -> item.id.ifBlank { "task_$idx" } }) { index, task ->
                val platform = task.resolvedPlatform
                val platformColor = platformAccentColor(platform, ext.accentBlue, ext.accentCyan, ext.success)
                val platformIcon = platformIcon(platform)
                val isVisited = task.id in visitedTaskIds
                val isClaimed = task.id in claimedTaskIds
                val dayLabel = if (task.durationDays == 1) "1 Day Free" else "${task.durationDays} Days Free"

                StaggeredCardEntrance(index = index) {
                    GlassNavyCard(highlightBorder = !isClaimed) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = platformIcon,
                                    contentDescription = platform.displayName,
                                    tint = platformColor,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                StatusPill(text = platform.displayName.uppercase(), color = platformColor)
                            }
                            StatusPill(
                                text = if (isClaimed) "CLAIMED" else dayLabel.uppercase(),
                                color = if (isClaimed) ext.success else ext.accentCyan,
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = task.title.ifBlank { platform.defaultTaskTitle },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when {
                                isClaimed -> "Task completed and claimed! Your free time-limited Premium key has been applied."
                                isVisited -> "Task opened! Copy your free reward key below or tap Claim & Unlock Premium now."
                                else -> "Tap the button below to open ${platform.displayName}, subscribe or follow, then return here to get your free key."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (!isClaimed) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val launched = runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(task.url)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    }.isSuccess
                                    onVisitTask(task)
                                    if (!launched) {
                                        onLinkUnavailable("Could not open link cleanly, but task reward is unlocked below.")
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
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
                                    text = if (isVisited) "RE-OPEN ${platform.displayName.uppercase()}" else "OPEN & COMPLETE TASK",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        AnimatedVisibility(visible = isVisited || isClaimed) {
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = ext.accentBlue.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, ext.accentBlue.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                                    text = "YOUR FREE BONUS KEY",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ext.accentCyan,
                                                )
                                                Text(
                                                    text = task.rewardKey,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                copyToClipboard(context, "NET FAST Bonus Key", task.rewardKey)
                                                onKeyCopied()
                                            },
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy key", modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Copy")
                                        }
                                    }
                                }

                                if (!isClaimed) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Button(
                                        onClick = { onClaimTask(task) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("bonus_claim_task_${task.id}"),
                                        colors = ButtonDefaults.buttonColors(containerColor = ext.success),
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "CLAIM & UNLOCK PREMIUM ($dayLabel)",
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
    }
}

private fun platformIcon(platform: BonusPlatform): ImageVector = when (platform) {
    BonusPlatform.YOUTUBE -> Icons.Filled.PlayCircle
    BonusPlatform.FACEBOOK -> Icons.Filled.ThumbUp
    BonusPlatform.TIKTOK -> Icons.Filled.PlayCircle
    BonusPlatform.INSTAGRAM -> Icons.Filled.Share
    BonusPlatform.WHATSAPP -> Icons.Filled.Share
    BonusPlatform.OTHER -> Icons.Filled.Public
}

private fun platformAccentColor(
    platform: BonusPlatform,
    accentBlue: Color,
    accentCyan: Color,
    successGreen: Color,
): Color = when (platform) {
    BonusPlatform.YOUTUBE -> Color(0xFFD32F2F)
    BonusPlatform.FACEBOOK -> Color(0xFF1877F2)
    BonusPlatform.TIKTOK -> accentCyan
    BonusPlatform.INSTAGRAM -> Color(0xFFC13584)
    BonusPlatform.WHATSAPP -> successGreen
    BonusPlatform.OTHER -> accentBlue
}
