package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.contact.OwnerContactHelper
import com.example.model.AppSettingsModel
import com.example.ui.components.GlassNavyCard
import com.example.ui.components.GmailLogoButton
import com.example.ui.components.NetFastBrandLogo
import com.example.ui.components.WhatsAppLogoButton
import com.example.ui.theme.LocalNetFastColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    userId: String,
    appSettings: AppSettingsModel,
    onBack: () -> Unit,
    onContactUnavailable: (String) -> Unit,
) {
    val ext = LocalNetFastColors.current
    val context = LocalContext.current
    var showContactDialog by remember { mutableStateOf(false) }
    var showDocDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("About NET FAST", style = MaterialTheme.typography.headlineMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 12.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
                start = 16.dp,
                end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                GlassNavyCard(highlightBorder = true) {
                    NetFastBrandLogo(iconSize = 38.dp, showSubtitle = true)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = ext.accentBlue, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Founder: ${appSettings.ownerName}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = appSettings.ownerTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.accentCyan,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "App Version: 1.0.0",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                GlassNavyCard {
                    Text("MISSION & OVERVIEW", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "NET FAST is an Android internet speed diagnostics, network optimization, and connection stability monitor. It provides real-time bandwidth speed tests, TCP latency probing, multi-resolver DNS benchmarking, continuous background stability monitoring, and dedicated PUBG Mobile & online gaming diagnostics through Free and Premium plans.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }

            item {
                GlassNavyCard {
                    Text("CORE FEATURES", style = MaterialTheme.typography.labelLarge, color = ext.accentBlue)
                    Spacer(modifier = Modifier.height(6.dp))
                    listOf(
                        "Real-Time Ping, Jitter, Packet Loss & Speed Testing",
                        "7-Step One Tap Boost with Honest Before & After Reports",
                        "PUBG Mobile, BGMI, Free Fire & CODM Stability Diagnostics",
                        "Multi-Resolver DNS Benchmarking (Cloudflare, Google, Quad9, Custom)",
                        "Foreground Network Monitor & Server-Verified Premium Keys",
                    ).forEach { feat ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 3.dp),
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ext.success, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(feat, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            showDocDialog = "Privacy Policy" to "NET FAST generates a random installation ID (NETFAST-XXXXXXXXXXXX) without IMEI tracking, collects zero browsing history, and verifies Premium subscriptions on Firebase."
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text("Privacy Policy", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = {
                            showDocDialog = "Terms & Conditions" to "NET FAST measures genuine network diagnostics and applies safe socket/DNS preferences without modifying game files or anti-cheat systems. Activation keys are single-use."
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text("Terms", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            item {
                Button(
                    onClick = { showContactDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                ) {
                    Text("Contact Owner", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showContactDialog) {
        AlertDialog(
            onDismissRequest = { showContactDialog = false },
            title = { Text("Contact NET FAST Owner", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    WhatsAppLogoButton(
                        onClick = {
                            val ok = OwnerContactHelper.launchWhatsApp(context, userId, "General Inquiry")
                            if (!ok) onContactUnavailable("WhatsApp is unavailable on this device.")
                            showContactDialog = false
                        },
                    )
                    GmailLogoButton(
                        onClick = {
                            val ok = OwnerContactHelper.launchEmail(context, userId, "General Inquiry")
                            if (!ok) onContactUnavailable("No email application is installed on this device.")
                            showContactDialog = false
                        },
                    )
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showContactDialog = false }) { Text("Close") } },
        )
    }

    showDocDialog?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { showDocDialog = null },
            title = { Text(title, style = MaterialTheme.typography.headlineMedium) },
            text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = { showDocDialog = null }) { Text("Close") } },
        )
    }
}
