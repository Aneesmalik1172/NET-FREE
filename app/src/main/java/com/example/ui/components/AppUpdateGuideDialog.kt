package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalNetFastColors
import java.util.Locale

const val OFFICIAL_APP_UPDATE_URL = "https://amtool.lovable.app/"

private const val UPDATE_GUIDE_TITLE_EN = "App Update Guide"
private const val UPDATE_GUIDE_BODY_EN =
    "If the app stops working properly, you face any problem or error, or when a new version is released, please update the app.\n\n" +
        "New updates can be released at any time, so keep checking regularly for the latest version."

private const val UPDATE_GUIDE_TITLE_UR = "ایپ اپ ڈیٹ گائیڈ"
private const val UPDATE_GUIDE_BODY_UR =
    "اگر ایپ ٹھیک کام نہ کر رہی ہو، ایپ میں کوئی مسئلہ یا ایرر آ رہا ہو، یا ایپ کا نیا ورژن آجائے تو براہ کرم ایپ کو اپ ڈیٹ کریں۔\n\n" +
        "ایپ کا نیا اپ ڈیٹ کسی بھی وقت آ سکتا ہے، اس لیے باقاعدگی سے چیک کرتے رہیں۔"

private val UPDATE_NARRATION_EN =
    "App Update Guide. If the app stops working properly, you face any problem or error, or when a new version is released, please update the app. " +
        "New updates can be released at any time, so keep checking regularly using the Check for Update button."

private val UPDATE_NARRATION_UR =
    "ایپ اپ ڈیٹ گائیڈ۔ اگر ایپ ٹھیک کام نہ کر رہی ہو، کوئی مسئلہ یا ایرر آ رہا ہو، یا نیا ورژن آجائے تو ایپ کو اپ ڈیٹ کریں۔ " +
        "نیا اپ ڈیٹ کسی بھی وقت آ سکتا ہے، اس لیے نیچے دیے گئے بٹن سے باقاعدگی سے چیک کرتے رہیں۔"

@Composable
fun AppUpdateGuideDialog(
    onDismiss: () -> Unit,
    onSpeakGuide: (String, Locale) -> Unit,
    onStopVoice: () -> Unit,
    onLinkUnavailable: (String) -> Unit,
    updateUrl: String = OFFICIAL_APP_UPDATE_URL,
) {
    val ext = LocalNetFastColors.current
    val context = LocalContext.current
    var activeVoiceLang by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { onStopVoice() }
    }

    Dialog(
        onDismissRequest = {
            onStopVoice()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.accentBlue.copy(alpha = 0.35f)),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("settings_update_guide_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header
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
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(ext.accentBlue, ext.accentCyan)),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SystemUpdate,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "App Updates",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "English & اردو Voice Guide",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.accentBlue,
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            onStopVoice()
                            onDismiss()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close update guide",
                        )
                    }
                }

                // English card + Voice button
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.accentBlue.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, ext.accentBlue.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = UPDATE_GUIDE_TITLE_EN,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ext.accentBlue,
                            )
                            OutlinedButton(
                                onClick = {
                                    if (activeVoiceLang == "en") {
                                        onStopVoice()
                                        activeVoiceLang = null
                                    } else {
                                        onSpeakGuide(UPDATE_NARRATION_EN, Locale.US)
                                        activeVoiceLang = "en"
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("update_guide_listen_en_button"),
                            ) {
                                Icon(
                                    imageVector = if (activeVoiceLang == "en") Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = if (activeVoiceLang == "en") "Stop English voice" else "Listen in English",
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (activeVoiceLang == "en") "Stop" else "Listen EN",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                        Text(
                            text = UPDATE_GUIDE_BODY_EN,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                // Urdu card + Voice button (RTL)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ext.success.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, ext.success.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = UPDATE_GUIDE_TITLE_UR,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.success,
                                )
                                OutlinedButton(
                                    onClick = {
                                        if (activeVoiceLang == "ur") {
                                            onStopVoice()
                                            activeVoiceLang = null
                                        } else {
                                            onSpeakGuide(UPDATE_NARRATION_UR, Locale("ur", "PK"))
                                            activeVoiceLang = "ur"
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("update_guide_listen_ur_button"),
                                ) {
                                    Icon(
                                        imageVector = if (activeVoiceLang == "ur") Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = if (activeVoiceLang == "ur") "آواز بند کریں" else "اردو میں سنیں",
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (activeVoiceLang == "ur") "روکیں" else "سنیں اردو",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                            Text(
                                text = UPDATE_GUIDE_BODY_UR,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }

                // Check for Update CTA button (opens https://amtool.lovable.app/)
                Button(
                    onClick = {
                        val opened = runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(updateUrl)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }.isSuccess
                        if (!opened) {
                            onLinkUnavailable("Could not open browser. Visit amtool.lovable.app to check updates.")
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("settings_check_update_web_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "CHECK FOR UPDATE",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }

                OutlinedButton(
                    onClick = {
                        onStopVoice()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text("Close")
                }
            }
        }
    }
}
