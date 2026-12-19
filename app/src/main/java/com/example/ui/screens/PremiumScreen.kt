package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.contact.OwnerContactHelper
import com.example.model.AppSettingsModel
import com.example.model.SubscriptionHistoryItem
import com.example.model.SubscriptionPlan
import com.example.model.UserProfile
import com.example.ui.components.GlassNavyCard
import com.example.ui.components.GmailLogoButton
import com.example.ui.components.PremiumLiveTimerCard
import com.example.ui.components.PremiumTimerButton
import com.example.ui.components.PremiumTimerDialog
import com.example.ui.components.StaggeredCardEntrance
import com.example.ui.components.StatusPill
import com.example.ui.components.UserIdCopyCard
import com.example.ui.components.WhatsAppLogoButton
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNetFastColors
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun PremiumScreen(
    userProfile: UserProfile,
    appSettings: AppSettingsModel,
    subscriptionHistory: List<SubscriptionHistoryItem>,
    isRedeemingKey: Boolean,
    onRedeemKey: (String) -> Unit,
    onUserIdCopied: () -> Unit,
    onContactUnavailable: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNetFastColors.current
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var purchaseDialogPlan by remember { mutableStateOf<SubscriptionPlan?>(null) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var activationKeyInput by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 640.dp),
    ) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Premium Plans", style = MaterialTheme.typography.labelLarge) },
                modifier = Modifier.testTag("tab_premium_plans"),
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Activate Key", style = MaterialTheme.typography.labelLarge) },
                modifier = Modifier.testTag("tab_activate_key"),
            )
        }

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "premium_tab_transition",
        ) { activeTab ->
            if (activeTab == 0) {
                LazyColumn(
                    modifier = Modifier.testTag("premium_plans_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        GlassNavyCard(highlightBorder = userProfile.isCurrentlyPremium) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = ext.accentBlue, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "NET FAST Premium",
                                        style = MaterialTheme.typography.headlineMedium,
                                    )
                                }
                                StatusPill(
                                    text = if (userProfile.isCurrentlyPremium) userProfile.resolvedPlan.displayName else "FREE TIER",
                                    color = if (userProfile.isCurrentlyPremium) ext.success else ext.accentBlue,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            PremiumLiveTimerCard(
                                userProfile = userProfile,
                                onOpenDetails = { showTimerDialog = true },
                                testTag = "premium_plans_timer_card",
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            val expiryText = userProfile.subscriptionExpiry?.toDate()?.let {
                                "Expires: ${SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it)}"
                            } ?: "Try Premium with our 3-Day Trial Pass (Rs 20) or pick a longer plan to unlock unlimited One-Tap Boost reports, PUBG stability insights, and priority DNS benchmarking."
                            Text(
                                text = expiryText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    itemsIndexed(SubscriptionPlan.purchasablePlans) { index, plan ->
                        val price = appSettings.priceFor(plan)
                        val isPopular = plan == SubscriptionPlan.THREE_WEEKS || plan == SubscriptionPlan.THREE_DAYS
                        StaggeredCardEntrance(index = index) {
                            GlassNavyCard(highlightBorder = isPopular) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = plan.displayName,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            if (plan == SubscriptionPlan.THREE_DAYS) {
                                                Spacer(modifier = Modifier.width(8.dp))
                                                StatusPill(text = "TRIAL PASS", color = ext.accentCyan)
                                            }
                                        }
                                        Text(
                                            text = "${plan.durationDays} Days • ${plan.highlight}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.accentCyan,
                                        )
                                    }
                                    Text(
                                        text = price,
                                        style = MaterialTheme.typography.headlineLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = ext.accentBlue,
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                val features = if (plan == SubscriptionPlan.THREE_DAYS) {
                                    listOf(
                                        "Full 3-Day Trial Access to All Premium Features",
                                        "Unlimited One-Tap Boost & Before/After Reports",
                                        "PUBG Stability Insights & Priority DNS Benchmarking",
                                    )
                                } else {
                                    listOf(
                                        "Unlimited One-Tap Boost & Before/After Reports",
                                        "PUBG Low-Jitter Monitoring & Troubleshooting Insights",
                                        "Priority Connection Health & Multi-DNS Benchmarking",
                                    )
                                }
                                features.forEach { feat ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(vertical = 2.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = ext.success,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(feat, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = { purchaseDialogPlan = plan },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("purchase_plan_${plan.code}"),
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                                ) {
                                    Text(
                                        text = if (plan == SubscriptionPlan.THREE_DAYS) "TRY 3-DAY PASS ($price)" else "PURCHASE ($price)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        GlassNavyCard {
                            Text(
                                text = "BOX 1 — USER ID",
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.accentBlue,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            UserIdCopyCard(
                                userId = userProfile.userId,
                                label = "READ-ONLY USER ID",
                                onCopied = onUserIdCopied,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Your unique NET FAST User ID is stored securely on this device. Send it when purchasing a plan, or enter any activation or bonus reward key below.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    item {
                        GlassNavyCard(highlightBorder = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "BOX 2 — PREMIUM ACTIVATION KEY",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ext.accentBlue,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                PremiumTimerButton(
                                    userProfile = userProfile,
                                    onClick = { showTimerDialog = true },
                                    testTag = "premium_activate_timer_button",
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            PremiumLiveTimerCard(
                                userProfile = userProfile,
                                onOpenDetails = { showTimerDialog = true },
                                testTag = "premium_activate_timer_card",
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = activationKeyInput,
                                onValueChange = { activationKeyInput = it.uppercase() },
                                label = { Text("Enter Activation Key (NF-XXXX-XXXX-XXXX-XXXX)", style = MaterialTheme.typography.bodyMedium) },
                                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("activation_key_input"),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { onRedeemKey(activationKeyInput) },
                                enabled = !isRedeemingKey && activationKeyInput.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("activate_premium_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                            ) {
                                Text(
                                    text = if (isRedeemingKey) "VERIFYING ON SERVER..." else "ACTIVATE PREMIUM",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    if (subscriptionHistory.isNotEmpty()) {
                        item {
                            Text(
                                text = "SUBSCRIPTION HISTORY",
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.accentBlue,
                            )
                        }
                        itemsIndexed(subscriptionHistory) { _, entry ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = ext.cardBackground,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "${entry.action} • ${SubscriptionPlan.fromCode(entry.plan).displayName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (entry.note.isNotBlank()) {
                                        Text(
                                            text = entry.note,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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

    // Purchase Contact Screen — STRICTLY ONLY TWO CONTACT BUTTONS (WhatsApp Logo & Gmail Logo)
    // Zero phone number or email address text displayed anywhere!
    purchaseDialogPlan?.let { plan ->
        AlertDialog(
            onDismissRequest = { purchaseDialogPlan = null },
            title = { Text("Purchase ${plan.displayName}", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Select a contact channel to send your pre-filled purchase request:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    WhatsAppLogoButton(
                        onClick = {
                            val launched = OwnerContactHelper.launchWhatsApp(
                                context = context,
                                userId = userProfile.userId,
                                selectedPlanLabel = "${plan.displayName} (${appSettings.priceFor(plan)})",
                            )
                            if (!launched) {
                                onContactUnavailable("WhatsApp is unavailable on this device. Please try Gmail.")
                            }
                            purchaseDialogPlan = null
                        },
                    )
                    GmailLogoButton(
                        onClick = {
                            val launched = OwnerContactHelper.launchEmail(
                                context = context,
                                userId = userProfile.userId,
                                selectedPlanLabel = "${plan.displayName} (${appSettings.priceFor(plan)})",
                            )
                            if (!launched) {
                                onContactUnavailable("No email application is installed on this device.")
                            }
                            purchaseDialogPlan = null
                        },
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { purchaseDialogPlan = null }) {
                    Text("Close")
                }
            },
        )
    }

    if (showTimerDialog) {
        PremiumTimerDialog(
            userProfile = userProfile,
            onDismiss = { showTimerDialog = false },
        )
    }
}
