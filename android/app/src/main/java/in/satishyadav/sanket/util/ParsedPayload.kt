package `in`.satishyadav.sanket.util

import `in`.satishyadav.sanket.data.HistoryEntry

/**
 * Strongly typed representation of any parsed QR or 1D barcode payload.
 * Pure Kotlin with zero Android or UI dependencies.
 */
sealed class ParsedPayload {
    abstract val raw: String
    abstract val mode: String
    abstract val format: String
    abstract val displayTitle: String
    abstract val displaySubtitle: String

    data class Url(
        override val raw: String,
        val url: String,
        val isHttps: Boolean,
        val isSuspicious: Boolean,
        val isAllowedForLaunch: Boolean,
        val hasWarning: Boolean,
        val warningMessage: String?
    ) : ParsedPayload() {
        override val mode: String = HistoryEntry.MODE_QR
        override val format: String = HistoryEntry.FORMAT_URL
        override val displayTitle: String = when {
            isSuspicious -> "Suspicious Link"
            !isHttps -> "Unencrypted HTTP Link"
            else -> "Website Link"
        }
        override val displaySubtitle: String = SecuritySanitizer.sanitizeDisplayText(url)
    }

    data class Wifi(
        override val raw: String,
        val ssid: String,
        val password: String,
        val authType: String,
        val isHidden: Boolean
    ) : ParsedPayload() {
        override val mode: String = HistoryEntry.MODE_QR
        override val format: String = HistoryEntry.FORMAT_WIFI
        override val displayTitle: String = ssid.ifBlank { "Wi-Fi Network" }
        override val displaySubtitle: String = if (authType.equals("nopass", ignoreCase = true)) {
            "Open network"
        } else {
            "$authType network"
        }
    }

    data class Upi(
        override val raw: String,
        val payeeAddress: String,
        val payeeName: String?,
        val amount: String?,
        val currency: String?,
        val transactionNote: String?,
        val transactionRef: String?,
        val merchantCode: String?
    ) : ParsedPayload() {
        override val mode: String = HistoryEntry.MODE_QR
        override val format: String = HistoryEntry.FORMAT_UPI
        override val displayTitle: String = payeeName?.takeIf { it.isNotBlank() } ?: payeeAddress
        override val displaySubtitle: String = buildString {
            if (!amount.isNullOrBlank()) {
                append(currency?.takeIf { it.isNotBlank() } ?: "INR")
                append(' ')
                append(amount)
                append(" • ")
            }
            append(payeeAddress)
        }
    }

    data class VCard(
        override val raw: String,
        val fullName: String?,
        val organization: String?,
        val title: String?,
        val phones: List<String>,
        val emails: List<String>,
        val websites: List<String>,
        val address: String?,
        val note: String?
    ) : ParsedPayload() {
        override val mode: String = HistoryEntry.MODE_QR
        override val format: String = HistoryEntry.FORMAT_VCARD
        override val displayTitle: String = fullName?.takeIf { it.isNotBlank() }
            ?: organization?.takeIf { it.isNotBlank() }
            ?: "Contact Card"
        override val displaySubtitle: String = listOfNotNull(
            organization?.takeIf { it.isNotBlank() && it != displayTitle },
            phones.firstOrNull(),
            emails.firstOrNull()
        ).joinToString(" • ").ifBlank { "vCard Contact" }
    }

    data class Email(
        override val raw: String,
        val recipients: List<String>,
        val cc: List<String>,
        val bcc: List<String>,
        val subject: String?,
        val body: String?
    ) : ParsedPayload() {
        override val mode: String = HistoryEntry.MODE_QR
        override val format: String = HistoryEntry.FORMAT_EMAIL
        override val displayTitle: String = recipients.joinToString(", ").ifBlank { "Email" }
        override val displaySubtitle: String = subject?.takeIf { it.isNotBlank() } ?: "Send email"
    }

    data class Sms(
        override val raw: String,
        val recipients: List<String>,
        val body: String?
    ) : ParsedPayload() {
        override val mode: String = HistoryEntry.MODE_QR
        override val format: String = HistoryEntry.FORMAT_SMS
        override val displayTitle: String = recipients.joinToString(", ").ifBlank { "SMS Message" }
        override val displaySubtitle: String = body?.takeIf { it.isNotBlank() } ?: "Send SMS"
    }

    data class Phone(
        override val raw: String,
        val phoneNumber: String
    ) : ParsedPayload() {
        override val mode: String = HistoryEntry.MODE_QR
        override val format: String = HistoryEntry.FORMAT_PHONE
        override val displayTitle: String = phoneNumber
        override val displaySubtitle: String = "Phone number"
    }

    data class Barcode(
        override val raw: String,
        override val format: String,
        val isValidFormat: Boolean,
        val validationError: String? = null
    ) : ParsedPayload() {
        override val mode: String = HistoryEntry.MODE_BARCODE
        override val displayTitle: String = raw
        override val displaySubtitle: String =
            BarcodeValidator.BarcodeFormat.fromFormatKey(format)?.displayName ?: format
    }

    data class Text(
        override val raw: String
    ) : ParsedPayload() {
        override val mode: String = HistoryEntry.MODE_QR
        override val format: String = HistoryEntry.FORMAT_TEXT
        override val displayTitle: String = "Plain Text"
        override val displaySubtitle: String = SecuritySanitizer.sanitizeDisplayText(raw)
    }
}
