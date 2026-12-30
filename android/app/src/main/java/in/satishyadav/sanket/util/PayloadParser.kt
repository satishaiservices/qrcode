package `in`.satishyadav.sanket.util

import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Pure-Kotlin payload parser for QR codes and 1D barcodes.
 *
 * Supported formats:
 * - URL (`http://`, `https://`, `www.`, and flagged dangerous schemes like `javascript:`)
 * - Wi-Fi (`WIFI:T:...;S:...;P:...;H:...;;`)
 * - UPI (`upi://pay?...`)
 * - vCard (`BEGIN:VCARD` ... `END:VCARD`)
 * - Email (`mailto:...`)
 * - SMS (`smsto:...` / `sms:...`)
 * - Phone (`tel:...`)
 * - 1D barcodes (`EAN_13`, `UPC_A`, `EAN_8`, `CODE_128`, `CODE_39`, `ITF`)
 * - Plain Text fallback
 */
object PayloadParser {

    /**
     * Parses [rawContent] into a typed [ParsedPayload].
     *
     * @param barcodeFormatHint Optional symbology key (e.g. from ML Kit) such as `EAN_13`,
     * `UPC_A`, `EAN_8`, `CODE_128`, `CODE_39`, or `ITF`.
     */
    fun parse(rawContent: String, barcodeFormatHint: String? = null): ParsedPayload {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) {
            return ParsedPayload.Text(raw = rawContent)
        }

        // 1. Explicit 1D barcode format hint (e.g., from scanner or generator)
        if (!barcodeFormatHint.isNullOrBlank()) {
            val barcodeFormat = BarcodeValidator.BarcodeFormat.fromFormatKey(barcodeFormatHint)
            if (barcodeFormat != null) {
                val result = BarcodeValidator.validate(barcodeFormat, trimmed)
                return ParsedPayload.Barcode(
                    raw = trimmed,
                    format = barcodeFormat.formatKey,
                    isValidFormat = result.isValid,
                    validationError = result.errorMessage
                )
            }
        }

        val lower = trimmed.lowercase(Locale.ROOT)

        // 2. Structured QR formats
        return when {
            lower.startsWith("wifi:") -> parseWifi(trimmed)
            lower.startsWith("upi://pay") -> parseUpi(trimmed)
            lower.startsWith("begin:vcard") -> parseVCard(trimmed)
            lower.startsWith("mailto:") -> parseEmail(trimmed)
            lower.startsWith("smsto:") || lower.startsWith("sms:") -> parseSms(trimmed)
            lower.startsWith("tel:") -> parsePhone(trimmed)
            lower.startsWith("http://") ||
                lower.startsWith("https://") ||
                SecuritySanitizer.hasDangerousScheme(trimmed) -> parseUrl(trimmed)
            lower.startsWith("www.") -> parseUrl("http://$trimmed", originalRaw = trimmed)
            else -> detectGs1Barcode(trimmed) ?: ParsedPayload.Text(raw = rawContent)
        }
    }

    private fun parseUrl(candidateUrl: String, originalRaw: String = candidateUrl): ParsedPayload.Url {
        val report = SecuritySanitizer.analyzeUrl(candidateUrl)
        return ParsedPayload.Url(
            raw = originalRaw,
            url = report.normalizedUrl,
            isHttps = report.isHttps,
            isSuspicious = report.isSuspicious,
            isAllowedForLaunch = report.isAllowedForLaunch,
            hasWarning = report.hasWarning,
            warningMessage = report.warningMessage
        )
    }

    private fun parseWifi(raw: String): ParsedPayload.Wifi {
        val body = raw.substring(5) // drop "WIFI:"
        val fields = mutableMapOf<String, String>()

        for (token in splitEscaped(body, ';')) {
            if (token.isEmpty()) continue
            val colonIndex = findFirstUnescaped(token, ':')
            if (colonIndex <= 0) continue
            val key = token.substring(0, colonIndex).trim().uppercase(Locale.ROOT)
            val value = unescapeWifiValue(token.substring(colonIndex + 1))
            fields[key] = value
        }

        val password = fields["P"].orEmpty()
        val authType = fields["T"]?.takeIf { it.isNotBlank() }?.uppercase(Locale.ROOT)
            ?: if (password.isEmpty()) "nopass" else "WPA"
        val isHidden = fields["H"]?.equals("true", ignoreCase = true) ?: false

        return ParsedPayload.Wifi(
            raw = raw,
            ssid = fields["S"].orEmpty(),
            password = password,
            authType = if (authType.equals("NOPASS", ignoreCase = true)) "nopass" else authType,
            isHidden = isHidden
        )
    }

    private fun parseUpi(raw: String): ParsedPayload.Upi {
        val queryString = raw.substringAfter('?', missingDelimiterValue = "")
        val params = parseQueryParams(queryString)

        return ParsedPayload.Upi(
            raw = raw,
            payeeAddress = params["pa"].orEmpty(),
            payeeName = params["pn"]?.takeIf { it.isNotBlank() },
            amount = params["am"]?.takeIf { it.isNotBlank() },
            currency = params["cu"]?.takeIf { it.isNotBlank() } ?: "INR",
            transactionNote = params["tn"]?.takeIf { it.isNotBlank() },
            transactionRef = params["tr"]?.takeIf { it.isNotBlank() },
            merchantCode = params["mc"]?.takeIf { it.isNotBlank() }
        )
    }

    private fun parseVCard(raw: String): ParsedPayload.VCard {
        val unfolded = raw
            .replace("\r\n ", "")
            .replace("\r\n\t", "")
            .replace("\n ", "")
            .replace("\n\t", "")

        var fullName: String? = null
        var structuredName: String? = null
        var organization: String? = null
        var title: String? = null
        var address: String? = null
        var note: String? = null
        val phones = mutableListOf<String>()
        val emails = mutableListOf<String>()
        val websites = mutableListOf<String>()

        for (line in unfolded.lineSequence()) {
            val trimmedLine = line.trim()
            if (trimmedLine.isEmpty()) continue
            val colonIndex = trimmedLine.indexOf(':')
            if (colonIndex <= 0) continue

            val keyPart = trimmedLine.substring(0, colonIndex)
            val key = keyPart.substringBefore(';').uppercase(Locale.ROOT)
            val value = unescapeVCardValue(trimmedLine.substring(colonIndex + 1).trim())
            if (value.isEmpty()) continue

            when (key) {
                "FN" -> fullName = value
                "N" -> {
                    val parts = value.split(';')
                    val family = parts.getOrNull(0)?.trim().orEmpty()
                    val given = parts.getOrNull(1)?.trim().orEmpty()
                    val middle = parts.getOrNull(2)?.trim().orEmpty()
                    val combined = listOf(given, middle, family)
                        .filter { it.isNotEmpty() }
                        .joinToString(" ")
                    if (combined.isNotEmpty()) {
                        structuredName = combined
                    }
                }
                "ORG" -> organization = value.split(';').firstOrNull { it.isNotBlank() }?.trim()
                "TITLE" -> title = value
                "TEL" -> phones += value
                "EMAIL" -> emails += value
                "URL" -> websites += value
                "ADR" -> {
                    val formatted = value.split(';')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .joinToString(", ")
                    if (formatted.isNotEmpty()) address = formatted
                }
                "NOTE" -> note = value
            }
        }

        return ParsedPayload.VCard(
            raw = raw,
            fullName = fullName ?: structuredName,
            organization = organization,
            title = title,
            phones = phones,
            emails = emails,
            websites = websites,
            address = address,
            note = note
        )
    }

    private fun parseEmail(raw: String): ParsedPayload.Email {
        val afterScheme = raw.substring(7) // drop "mailto:"
        val addressPart = afterScheme.substringBefore('?')
        val queryPart = afterScheme.substringAfter('?', missingDelimiterValue = "")
        val params = parseQueryParams(queryPart)

        val recipients = splitCsvEmails(percentDecodeSafe(addressPart))
        val toFromQuery = params["to"]?.let(::splitCsvEmails).orEmpty()
        val cc = params["cc"]?.let(::splitCsvEmails).orEmpty()
        val bcc = params["bcc"]?.let(::splitCsvEmails).orEmpty()

        return ParsedPayload.Email(
            raw = raw,
            recipients = (recipients + toFromQuery).distinct(),
            cc = cc,
            bcc = bcc,
            subject = params["subject"]?.takeIf { it.isNotBlank() },
            body = params["body"]?.takeIf { it.isNotBlank() }
        )
    }

    private fun parseSms(raw: String): ParsedPayload.Sms {
        val lower = raw.lowercase(Locale.ROOT)
        return if (lower.startsWith("smsto:")) {
            val afterScheme = raw.substring(6)
            val colonIndex = afterScheme.indexOf(':')
            val recipientsPart = if (colonIndex >= 0) afterScheme.substring(0, colonIndex) else afterScheme
            val bodyPart = if (colonIndex >= 0) afterScheme.substring(colonIndex + 1) else null
            ParsedPayload.Sms(
                raw = raw,
                recipients = splitCsvEmails(recipientsPart),
                body = bodyPart?.takeIf { it.isNotEmpty() }
            )
        } else {
            val afterScheme = raw.substring(4) // drop "sms:"
            val recipientsPart = afterScheme.substringBefore('?')
            val queryPart = afterScheme.substringAfter('?', missingDelimiterValue = "")
            val params = parseQueryParams(queryPart)
            ParsedPayload.Sms(
                raw = raw,
                recipients = splitCsvEmails(percentDecodeSafe(recipientsPart)),
                body = params["body"]?.takeIf { it.isNotEmpty() }
            )
        }
    }

    private fun parsePhone(raw: String): ParsedPayload.Phone {
        val number = raw.substring(4).substringBefore(';').trim()
        return ParsedPayload.Phone(raw = raw, phoneNumber = number)
    }

    private fun detectGs1Barcode(candidate: String): ParsedPayload.Barcode? {
        if (!candidate.all { it in '0'..'9' }) return null
        val format = when (candidate.length) {
            13 -> BarcodeValidator.BarcodeFormat.EAN_13
            12 -> BarcodeValidator.BarcodeFormat.UPC_A
            8 -> BarcodeValidator.BarcodeFormat.EAN_8
            else -> return null
        }
        return if (BarcodeValidator.isCompleteValidGs1(format, candidate)) {
            ParsedPayload.Barcode(
                raw = candidate,
                format = format.formatKey,
                isValidFormat = true
            )
        } else {
            null
        }
    }

    private fun splitEscaped(input: String, delimiter: Char): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var escaped = false

        for (ch in input) {
            if (escaped) {
                current.append('\\').append(ch)
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == delimiter) {
                parts += current.toString()
                current.setLength(0)
            } else {
                current.append(ch)
            }
        }
        if (escaped) current.append('\\')
        if (current.isNotEmpty()) parts += current.toString()
        return parts
    }

    private fun findFirstUnescaped(input: String, target: Char): Int {
        var escaped = false
        for (i in input.indices) {
            val ch = input[i]
            if (escaped) {
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == target) {
                return i
            }
        }
        return -1
    }

    private fun unescapeWifiValue(value: String): String {
        val result = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                result.append(value[i + 1])
                i += 2
            } else {
                result.append(ch)
                i += 1
            }
        }
        return result.toString()
    }

    private fun unescapeVCardValue(value: String): String =
        value
            .replace("\\n", "\n")
            .replace("\\N", "\n")
            .replace("\\,", ",")
            .replace("\\;", ";")
            .replace("\\\\", "\\")

    private fun parseQueryParams(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val result = linkedMapOf<String, String>()
        for (pair in query.split('&')) {
            if (pair.isBlank()) continue
            val eqIndex = pair.indexOf('=')
            val key = if (eqIndex >= 0) pair.substring(0, eqIndex) else pair
            val rawValue = if (eqIndex >= 0) pair.substring(eqIndex + 1) else ""
            result[urlDecodeSafe(key).lowercase(Locale.ROOT)] = urlDecodeSafe(rawValue)
        }
        return result
    }

    private fun splitCsvEmails(input: String): List<String> =
        input.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    /** Decodes `%XX` sequences in URI paths without converting literal `+` into a space. */
    private fun percentDecodeSafe(value: String): String =
        urlDecodeSafe(value.replace("+", "%2B"))

    private fun urlDecodeSafe(value: String): String =
        try {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        } catch (_: IllegalArgumentException) {
            value
        }
}
