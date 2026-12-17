package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.auth.GoogleSignInButton
import com.example.ui.components.GlassNavyCard
import com.example.ui.theme.LocalNetFastColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminLoginScreen(
    isSignedInWithGoogle: Boolean,
    signedInEmail: String?,
    isBusy: Boolean,
    mustChangeInitialPassword: Boolean,
    adminMessage: String?,
    onLogin: (String) -> Unit,
    onSetupInitialPassword: (String) -> Unit,
    onChangeInitialPassword: (String, String) -> Unit,
    onBack: () -> Unit,
    onAuthError: (String) -> Unit,
) {
    val ext = LocalNetFastColors.current
    var password by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var showFirstTimeSetup by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Owner Admin Login", style = MaterialTheme.typography.headlineMedium) },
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
                .widthIn(max = 560.dp),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
                start = 16.dp,
                end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                GlassNavyCard(highlightBorder = true) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = ext.accentBlue)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Owner: ANEES MALIK",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Administrative operations require verified Google Owner sign-in and server-side password authentication.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!isSignedInWithGoogle) {
                item {
                    GlassNavyCard {
                        Text(
                            text = "Step 1: Authenticate Owner Google Account",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        GoogleSignInButton(
                            label = "Sign in with Owner Google Account",
                            onAuthError = onAuthError,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else if (mustChangeInitialPassword) {
                item {
                    GlassNavyCard(highlightBorder = true) {
                        Text(
                            text = "Mandatory First-Setup Password Change",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ext.warning,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "You signed in with the initial setup password. Set a new strong owner password (10+ characters) to continue.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Current Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = { newPassword = it },
                            label = { Text("New Strong Password (min 10 chars)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { onChangeInitialPassword(password, newPassword) },
                            enabled = !isBusy && newPassword.length >= 10,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Text("SET NEW OWNER PASSWORD", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            } else {
                item {
                    GlassNavyCard {
                        Text(
                            text = "Signed in: ${signedInEmail ?: "Verified Account"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.accentCyan,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text(if (showFirstTimeSetup) "Set Initial Owner Password (10+ chars)" else "Owner Admin Password") },
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_password_input"),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        if (!showFirstTimeSetup) {
                            Button(
                                onClick = { onLogin(password) },
                                enabled = !isBusy && password.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_login_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                            ) {
                                Text(if (isBusy) "VERIFYING..." else "UNLOCK ADMIN DASHBOARD", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = { onSetupInitialPassword(password) },
                                enabled = !isBusy && password.length >= 10,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                            ) {
                                Text(if (isBusy) "SAVING..." else "CLAIM INITIAL ADMIN PASSWORD", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(onClick = { showFirstTimeSetup = !showFirstTimeSetup }) {
                            Text(
                                if (showFirstTimeSetup) "Back to Standard Admin Login"
                                else "First-time setup? Initialize Admin Password",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }

            if (!adminMessage.isNullOrBlank()) {
                item {
                    GlassNavyCard {
                        Text(
                            text = adminMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.warning,
                        )
                    }
                }
            }
        }
    }
}
