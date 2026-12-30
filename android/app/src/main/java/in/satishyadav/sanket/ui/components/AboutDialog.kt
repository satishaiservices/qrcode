package `in`.satishyadav.sanket.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import `in`.satishyadav.sanket.util.IntentLauncher
import `in`.satishyadav.sanket.util.ParsedPayload

private const val DEVELOPER_WEBSITE = "https://www.satishyadav.in"
private const val DEVELOPER_EMAIL = "hello@satishyadav.in"
private const val DEVELOPER_LINKEDIN = "https://www.linkedin.com/in/satish-yadav-69133317a/"
private const val DEVELOPER_PHONE_DISPLAY = "+91-973-833-0729"
private const val DEVELOPER_PHONE_URI = "tel:+919738330729"
private const val DEVELOPER_WHATSAPP_NUMBER = "+919738330729"
private const val DEVELOPER_WHATSAPP_URL = "https://wa.me/919738330729"

/**
 * About dialog displaying Sanket branding, offline-privacy badge, and developer profile card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutDialog(
    onDismiss: () -> Unit,
    versionLabel: String = "v1.0"
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SanketEmblem()

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Sanket $versionLabel",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(8.dp))

                // 100% Offline & Ad-Free badge
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "100% Offline & Ad-Free",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Developer profile card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Satish Yadav",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Senior Software Development Engineer",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Text(
                            text = "Crafting fast, privacy-respecting offline tools with clean native engineering. Zero trackers, zero ads, and zero cloud dependencies.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Start
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        // Responsive FlowRow so all 5 pills wrap cleanly without clipping on narrow screens.
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AboutLinkPill(
                                icon = Icons.Rounded.Language,
                                label = "Website",
                                onClick = {
                                    val result = IntentLauncher.openUrl(context, DEVELOPER_WEBSITE)
                                    if (result is IntentLauncher.LaunchResult.Failed) {
                                        IntentLauncher.copyToClipboard(context, "Website", DEVELOPER_WEBSITE)
                                        Toast.makeText(context, "Website URL copied", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            AboutLinkPill(
                                icon = Icons.Rounded.Email,
                                label = "Email",
                                onClick = {
                                    val result = IntentLauncher.sendEmail(
                                        context,
                                        ParsedPayload.Email(
                                            raw = "mailto:$DEVELOPER_EMAIL",
                                            recipients = listOf(DEVELOPER_EMAIL),
                                            cc = emptyList(),
                                            bcc = emptyList(),
                                            subject = "Sanket App Feedback",
                                            body = null
                                        )
                                    )
                                    if (result is IntentLauncher.LaunchResult.Failed) {
                                        IntentLauncher.copyToClipboard(context, "Email", DEVELOPER_EMAIL)
                                        Toast.makeText(context, "Email address copied", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            AboutLinkPill(
                                icon = Icons.Rounded.Link,
                                label = "LinkedIn",
                                onClick = {
                                    val result = IntentLauncher.openUrl(context, DEVELOPER_LINKEDIN)
                                    if (result is IntentLauncher.LaunchResult.Failed) {
                                        IntentLauncher.copyToClipboard(context, "LinkedIn", DEVELOPER_LINKEDIN)
                                        Toast.makeText(context, "LinkedIn URL copied", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            AboutLinkPill(
                                icon = Icons.Rounded.Call,
                                label = DEVELOPER_PHONE_DISPLAY,
                                onClick = {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse(DEVELOPER_PHONE_URI))
                                    try {
                                        context.startActivity(dialIntent)
                                    } catch (_: Exception) {
                                        IntentLauncher.copyToClipboard(context, "Phone", DEVELOPER_PHONE_DISPLAY)
                                        Toast.makeText(context, "Phone number copied", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            AboutLinkPill(
                                icon = Icons.AutoMirrored.Rounded.Chat,
                                label = "WhatsApp",
                                onClick = {
                                    val whatsappIntent = Intent(Intent.ACTION_VIEW, Uri.parse(DEVELOPER_WHATSAPP_URL))
                                    try {
                                        context.startActivity(whatsappIntent)
                                    } catch (_: Exception) {
                                        IntentLauncher.copyToClipboard(context, "WhatsApp", DEVELOPER_WHATSAPP_NUMBER)
                                        Toast.makeText(
                                            context,
                                            "WhatsApp unavailable — number copied",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape
                ) {
                    Text(text = "Close")
                }
            }
        }
    }
}

@Composable
private fun SanketEmblem() {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(primary),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(36.dp)) {
            val stroke = 2.8.dp.toPx()
            val corner = 8.dp.toPx()
            val w = size.width
            val h = size.height

            // Outer viewfinder corner brackets
            drawLine(onPrimary, Offset(0f, corner), Offset(0f, 0f), stroke, StrokeCap.Round)
            drawLine(onPrimary, Offset(0f, 0f), Offset(corner, 0f), stroke, StrokeCap.Round)
            drawLine(onPrimary, Offset(w - corner, 0f), Offset(w, 0f), stroke, StrokeCap.Round)
            drawLine(onPrimary, Offset(w, 0f), Offset(w, corner), stroke, StrokeCap.Round)
            drawLine(onPrimary, Offset(0f, h - corner), Offset(0f, h), stroke, StrokeCap.Round)
            drawLine(onPrimary, Offset(0f, h), Offset(corner, h), stroke, StrokeCap.Round)
            drawLine(onPrimary, Offset(w - corner, h), Offset(w, h), stroke, StrokeCap.Round)
            drawLine(onPrimary, Offset(w, h), Offset(w, h - corner), stroke, StrokeCap.Round)

            // Miniature QR squares (top-left & top-right) + tiny modules
            val pad = 7.dp.toPx()
            val boxSize = 8.5.dp.toPx()
            val innerCorner = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            drawRoundRect(onPrimary, Offset(pad, pad), Size(boxSize, boxSize), innerCorner)
            drawRoundRect(onPrimary, Offset(w - pad - boxSize, pad), Size(boxSize, boxSize), innerCorner)
            drawRoundRect(onPrimary, Offset(pad, pad + boxSize + 3.dp.toPx()), Size(boxSize * 0.45f, boxSize * 0.45f), innerCorner)
            drawRoundRect(onPrimary, Offset(w - pad - boxSize * 0.45f, pad + boxSize + 3.dp.toPx()), Size(boxSize * 0.45f, boxSize * 0.45f), innerCorner)

            // Crisp miniature barcode lines along the bottom edge
            val barTop = h - pad - 6.dp.toPx()
            val barH = 6.dp.toPx()
            val barXs = listOf(0f, 4f, 7f, 11f, 14f, 18f)
            val barWs = listOf(2f, 1.5f, 2.5f, 1.5f, 2.5f, 2f)
            for (i in barXs.indices) {
                drawRect(
                    color = onPrimary,
                    topLeft = Offset(pad + barXs[i].dp.toPx(), barTop),
                    size = Size(barWs[i].dp.toPx(), barH)
                )
            }
        }
    }
}

@Composable
private fun AboutLinkPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
