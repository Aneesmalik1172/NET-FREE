package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNetFastColors
import com.example.ui.theme.VioletGlow

fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

/**
 * Original colorful multi-tone NET FAST shield + lightning emblem.
 */
@Composable
fun ColorfulShieldBoltEmblem(
    modifier: Modifier = Modifier,
    accentColors: List<Color> = listOf(ElectricBlue, CyanPulse, EmeraldBright, VioletGlow),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val shield = Path().apply {
            moveTo(w * 0.50f, h * 0.05f)
            lineTo(w * 0.91f, h * 0.21f)
            lineTo(w * 0.85f, h * 0.64f)
            quadraticTo(w * 0.76f, h * 0.88f, w * 0.50f, h * 0.96f)
            quadraticTo(w * 0.24f, h * 0.88f, w * 0.15f, h * 0.64f)
            lineTo(w * 0.09f, h * 0.21f)
            close()
        }
        drawPath(
            path = shield,
            brush = Brush.linearGradient(
                colors = accentColors,
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
        )
        drawPath(
            path = shield,
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.65f), CyanPulse.copy(alpha = 0.45f)),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
            style = Stroke(width = w * 0.045f, join = StrokeJoin.Round),
        )
        val innerHighlight = Path().apply {
            moveTo(w * 0.50f, h * 0.11f)
            lineTo(w * 0.83f, h * 0.24f)
            lineTo(w * 0.78f, h * 0.44f)
            quadraticTo(w * 0.50f, h * 0.36f, w * 0.21f, h * 0.44f)
            lineTo(w * 0.17f, h * 0.24f)
            close()
        }
        drawPath(
            path = innerHighlight,
            color = Color.White.copy(alpha = 0.16f),
        )
        val bolt = Path().apply {
            moveTo(w * 0.56f, h * 0.22f)
            lineTo(w * 0.33f, h * 0.53f)
            lineTo(w * 0.49f, h * 0.53f)
            lineTo(w * 0.43f, h * 0.80f)
            lineTo(w * 0.68f, h * 0.46f)
            lineTo(w * 0.52f, h * 0.46f)
            close()
        }
        drawPath(path = bolt, color = Color.White)
    }
}

@Composable
fun NetFastBrandLogo(
    modifier: Modifier = Modifier,
    iconSize: Dp = 30.dp,
    showSubtitle: Boolean = false,
) {
    val ext = LocalNetFastColors.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ColorfulShieldBoltEmblem(modifier = Modifier.size(iconSize))
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "NET ",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "FAST",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = ext.accentBlue,
                )
            }
            if (showSubtitle) {
                Text(
                    text = "INTERNET SPEED OPTIMIZER",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun StaggeredCardEntrance(
    index: Int,
    content: @Composable () -> Unit,
) {
    val visible = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay((index * 25L).coerceAtMost(120L))
        visible.value = true
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = visible.value,
        enter = androidx.compose.animation.fadeIn(
            animationSpec = androidx.compose.animation.core.tween(200),
        ) + androidx.compose.animation.slideInVertically(
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = 0.82f,
                stiffness = 460f,
            ),
            initialOffsetY = { it / 6 },
        ),
    ) {
        content()
    }
}

@Composable
fun GlassNavyCard(
    modifier: Modifier = Modifier,
    highlightBorder: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ext = LocalNetFastColors.current
    val borderStroke = if (highlightBorder) {
        BorderStroke(
            width = 1.4.dp,
            brush = Brush.linearGradient(listOf(ext.accentBlue, ext.accentCyan)),
        )
    } else {
        BorderStroke(1.dp, ext.cardBorder.copy(alpha = if (ext.isDark) 0.90f else 0.95f))
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = ext.cardBackground,
        border = borderStroke,
        shadowElevation = if (ext.isDark) 0.dp else 4.dp,
        tonalElevation = if (ext.isDark) 2.dp else 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            content = content,
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNetFastColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = if (ext.isDark) 0.18f else 0.11f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.42f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun UserIdCopyCard(
    userId: String,
    label: String = "YOUR NET FAST USER ID",
    onCopied: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val ext = LocalNetFastColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = ext.cardElevated,
        border = BorderStroke(1.dp, ext.accentBlue.copy(alpha = 0.30f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.accentCyan,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = userId,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("user_id_text"),
                )
            }
            IconButton(
                onClick = {
                    copyToClipboard(context, "NET FAST User ID", userId)
                    onCopied()
                },
                modifier = Modifier.testTag("copy_user_id_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy NET FAST User ID",
                    tint = ext.accentBlue,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun TelemetryTile(
    label: String,
    value: String,
    accent: Color = LocalNetFastColors.current.accentBlue,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNetFastColors.current
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (ext.isDark) ext.cardBackground else Color(0xFFF9FBFF),
        border = BorderStroke(1.dp, ext.cardBorder),
    ) {
        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Brand WhatsApp contact button — renders ONLY the WhatsApp logo & button label.
 * Never displays the phone number.
 */
@Composable
fun WhatsAppLogoButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNetFastColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("whatsapp_contact_button"),
        shape = MaterialTheme.shapes.medium,
        color = Color(0xFF25D366).copy(alpha = if (ext.isDark) 0.18f else 0.12f),
        border = BorderStroke(1.5.dp, Color(0xFF16A34A)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Canvas(modifier = Modifier.size(26.dp)) {
                val r = size.minDimension / 2f
                drawCircle(color = Color(0xFF25D366), radius = r * 0.92f)
                val tail = Path().apply {
                    moveTo(size.width * 0.20f, size.height * 0.72f)
                    lineTo(size.width * 0.08f, size.height * 0.94f)
                    lineTo(size.width * 0.34f, size.height * 0.85f)
                    close()
                }
                drawPath(path = tail, color = Color(0xFF25D366))
                val handset = Path().apply {
                    moveTo(size.width * 0.36f, size.height * 0.33f)
                    quadraticTo(size.width * 0.34f, size.height * 0.60f, size.width * 0.65f, size.height * 0.64f)
                }
                drawPath(
                    path = handset,
                    color = Color.White,
                    style = Stroke(width = size.width * 0.11f, cap = StrokeCap.Round),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "WhatsApp",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ext.whatsappText,
            )
        }
    }
}

/**
 * Brand Gmail contact button — renders ONLY the Gmail logo & button label.
 * Never displays the email address.
 */
@Composable
fun GmailLogoButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNetFastColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("gmail_contact_button"),
        shape = MaterialTheme.shapes.medium,
        color = Color(0xFFEA4335).copy(alpha = if (ext.isDark) 0.16f else 0.10f),
        border = BorderStroke(1.5.dp, Color(0xFFDC2626)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Canvas(modifier = Modifier.size(26.dp)) {
                val w = size.width
                val h = size.height
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(w * 0.06f, h * 0.18f),
                    size = androidx.compose.ui.geometry.Size(w * 0.88f, h * 0.64f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.10f, w * 0.10f),
                )
                val mPath = Path().apply {
                    moveTo(w * 0.14f, h * 0.72f)
                    lineTo(w * 0.14f, h * 0.28f)
                    lineTo(w * 0.50f, h * 0.55f)
                    lineTo(w * 0.86f, h * 0.28f)
                    lineTo(w * 0.86f, h * 0.72f)
                }
                drawPath(
                    path = mPath,
                    color = Color(0xFFEA4335),
                    style = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Gmail",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ext.gmailText,
            )
        }
    }
}
