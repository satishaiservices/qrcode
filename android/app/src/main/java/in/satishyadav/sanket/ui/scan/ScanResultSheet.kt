package `in`.satishyadav.sanket.ui.scan

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.satishyadav.sanket.util.BarcodeValidator
import `in`.satishyadav.sanket.util.IntentLauncher
import `in`.satishyadav.sanket.util.ParsedPayload
import `in`.satishyadav.sanket.util.SecuritySanitizer

/**
 * Preview bottom sheet shown after every scan (live camera or gallery).
 * Never auto-launches links or apps; user inspects the full decoded content first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanResultSheet(
    scannedCode: ScannedCode,
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val payload = scannedCode.payload

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Badge row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PayloadBadge(label = badgeLabelFor(payload))
                if (scannedCode.fromGallery) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "From Gallery",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = payload.displayTitle,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )

            // Warning banner for non-HTTPS or suspicious URLs
            if (payload is ParsedPayload.Url && payload.hasWarning) {
                val isCritical = payload.isSuspicious || !payload.isAllowedForLaunch
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = if (isCritical) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isCritical) {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (isCritical) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = payload.warningMessage ?: "Review this link carefully before opening.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isCritical) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            }
                        )
                    }
                }
            }

            // Structured preview card for rich payloads
            StructuredPayloadDetails(payload = payload)

            // Full raw decoded content (always inspectable & selectable)
            val rawBgColor = if (payload is ParsedPayload.Url && payload.hasWarning) {
                if (payload.isSuspicious || !payload.isAllowedForLaunch) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
                }
            } else {
                MaterialTheme.colorScheme.background
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = rawBgColor,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                SelectionContainer {
                    Text(
                        text = SecuritySanitizer.sanitizeDisplayText(scannedCode.rawValue),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = if (payload is ParsedPayload.Url || payload is ParsedPayload.Barcode) {
                                FontFamily.Monospace
                            } else {
                                FontFamily.SansSerif
                            }
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // Primary Smart Action Button
            val primaryAction = primaryActionFor(payload)
            Button(
                onClick = {
                    val result = IntentLauncher.launch(context, payload)
                    when (result) {
                        is IntentLauncher.LaunchResult.Launched -> Unit
                        is IntentLauncher.LaunchResult.CopiedFallback -> onFeedback(result.message)
                        is IntentLauncher.LaunchResult.Blocked -> onFeedback(result.reason)
                        is IntentLauncher.LaunchResult.Failed -> onFeedback(result.reason)
                    }
                },
                enabled = primaryAction.enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = primaryAction.icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = primaryAction.label)
            }

            // Secondary actions: Copy & Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        IntentLauncher.copyToClipboard(
                            context = context,
                            label = payload.displayTitle,
                            text = scannedCode.rawValue
                        )
                        onFeedback("Copied to clipboard")
                    },
                    modifier = Modifier.weight(1f),
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Copy")
                }

                OutlinedButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, scannedCode.rawValue)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share decoded content"))
                    },
                    modifier = Modifier.weight(1f),
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Share")
                }
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Close & Scan Again")
            }
        }
    }
}

@Composable
private fun PayloadBadge(label: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun StructuredPayloadDetails(payload: ParsedPayload) {
    when (payload) {
        is ParsedPayload.Wifi -> {
            var showPassword by remember { mutableStateOf(false) }
            DetailCard {
                DetailRow(label = "Network", value = payload.ssid.ifBlank { "—" })
                DetailRow(label = "Security", value = payload.authType)
                if (payload.password.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Password",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (showPassword) payload.password else "•".repeat(payload.password.length.coerceAtMost(12)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    }
                }
            }
        }

        is ParsedPayload.Upi -> DetailCard {
            payload.payeeName?.let { DetailRow(label = "Payee", value = it) }
            DetailRow(label = "UPI ID", value = payload.payeeAddress)
            payload.amount?.let { DetailRow(label = "Amount", value = "${payload.currency ?: "INR"} $it") }
            payload.transactionNote?.let { DetailRow(label = "Note", value = it) }
        }

        is ParsedPayload.VCard -> DetailCard {
            payload.fullName?.let { DetailRow(label = "Name", value = it) }
            payload.organization?.let { DetailRow(label = "Organization", value = it) }
            payload.title?.let { DetailRow(label = "Title", value = it) }
            if (payload.phones.isNotEmpty()) {
                DetailRow(label = "Phone", value = payload.phones.joinToString(", "))
            }
            if (payload.emails.isNotEmpty()) {
                DetailRow(label = "Email", value = payload.emails.joinToString(", "))
            }
            payload.address?.let { DetailRow(label = "Address", value = it) }
        }

        is ParsedPayload.Email -> DetailCard {
            if (payload.recipients.isNotEmpty()) {
                DetailRow(label = "To", value = payload.recipients.joinToString(", "))
            }
            if (payload.cc.isNotEmpty()) {
                DetailRow(label = "Cc", value = payload.cc.joinToString(", "))
            }
            payload.subject?.let { DetailRow(label = "Subject", value = it) }
        }

        is ParsedPayload.Sms -> DetailCard {
            if (payload.recipients.isNotEmpty()) {
                DetailRow(label = "To", value = payload.recipients.joinToString(", "))
            }
            payload.body?.let { DetailRow(label = "Message", value = it) }
        }

        is ParsedPayload.Barcode -> if (!payload.isValidFormat && !payload.validationError.isNullOrBlank()) {
            DetailCard {
                DetailRow(label = "Check", value = payload.validationError)
            }
        }

        is ParsedPayload.Url, is ParsedPayload.Phone, is ParsedPayload.Text -> Unit
    }
}

@Composable
private fun DetailCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private data class SmartActionSpec(
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean = true
)

private fun primaryActionFor(payload: ParsedPayload): SmartActionSpec = when (payload) {
    is ParsedPayload.Url -> SmartActionSpec(
        label = if (payload.isAllowedForLaunch) "Open Link" else "Blocked Unsafe Link",
        icon = Icons.Rounded.OpenInBrowser,
        enabled = payload.isAllowedForLaunch
    )
    is ParsedPayload.Wifi -> SmartActionSpec(label = "Connect Wi-Fi", icon = Icons.Rounded.Wifi)
    is ParsedPayload.Upi -> SmartActionSpec(label = "Pay UPI", icon = Icons.Rounded.AccountBalanceWallet)
    is ParsedPayload.VCard -> SmartActionSpec(label = "Add to Contacts", icon = Icons.Rounded.PersonAdd)
    is ParsedPayload.Email -> SmartActionSpec(label = "Send Email", icon = Icons.Rounded.Email)
    is ParsedPayload.Sms -> SmartActionSpec(label = "Send SMS", icon = Icons.Rounded.Sms)
    is ParsedPayload.Phone -> SmartActionSpec(label = "Call Number", icon = Icons.Rounded.Call)
    is ParsedPayload.Barcode -> SmartActionSpec(label = "Copy Code", icon = Icons.Rounded.ContentCopy)
    is ParsedPayload.Text -> SmartActionSpec(label = "Copy Text", icon = Icons.Rounded.QrCode2)
}

private fun badgeLabelFor(payload: ParsedPayload): String = when (payload) {
    is ParsedPayload.Barcode ->
        BarcodeValidator.BarcodeFormat.fromFormatKey(payload.format)?.displayName ?: payload.format
    else -> payload.format
}
