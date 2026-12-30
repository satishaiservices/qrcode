package `in`.satishyadav.sanket.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.geometry.Offset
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

/**
 * About dialog displaying Sanket branding, offline-privacy badge, and developer profile card.
 */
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

                        AboutLinkPill(
                            icon = Icons.Rounded.Language,
                            label = "Website",
                            value = "www.satishyadav.in",
                            onClick = { IntentLauncher.openUrl(context, DEVELOPER_WEBSITE) }
                        )
                        AboutLinkPill(
                            icon = Icons.Rounded.Email,
                            label = "Email",
                            value = DEVELOPER_EMAIL,
                            onClick = {
                                IntentLauncher.sendEmail(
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
                            }
                        )
                        AboutLinkPill(
                            icon = Icons.Rounded.Link,
                            label = "LinkedIn",
                            value = "satish-yadav",
                            onClick = { IntentLauncher.openUrl(context, DEVELOPER_LINKEDIN) }
                        )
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
        Canvas(modifier = Modifier.size(34.dp)) {
            val stroke = 3.5.dp.toPx()
            val corner = 9.dp.toPx()
            val w = size.width
            val h = size.height

            // Top-left bracket
            drawLine(onPrimary, Offset(0f, corner), Offset(0f, 0f), stroke, StrokeCap.Round)
            drawLine(onPrimary, Offset(0f, 0f), Offset(corner, 0f), stroke, StrokeCap.Round)
            // Top-right bracket
            drawLine(onPrimary, Offset(w - corner, 0f), Offset(w, 0f), stroke, StrokeCap.Round)
            drawLine(onPrimary, Offset(w, 0f), Offset(w, corner), stroke, StrokeCap.Round)
            // Bottom-left bracket
            drawLine(onPrimary, Offset(0f, h - corner), Offset(0f, h), stroke, StrokeCap.Round)
            drawLine(onPrimary, Offset(0f, h), Offset(corner, h), stroke, StrokeCap.Round)
            // Bottom-right bracket
            drawLine(onPrimary, Offset(w - corner, h), Offset(w, h), stroke, StrokeCap.Round)
            drawLine(onPrimary, Offset(w, h), Offset(w, h - corner), stroke, StrokeCap.Round)

            // Center signal dot
            drawCircle(
                color = onPrimary,
                radius = 4.5.dp.toPx(),
                center = Offset(w / 2f, h / 2f)
            )
        }
    }
}

@Composable
private fun AboutLinkPill(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End
            )
        }
    }
}
