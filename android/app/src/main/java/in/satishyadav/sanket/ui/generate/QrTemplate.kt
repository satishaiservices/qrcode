package `in`.satishyadav.sanket.ui.generate

import `in`.satishyadav.sanket.data.HistoryEntry
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Available QR Code generator templates (URL and Text are intentionally separate).
 */
enum class QrTemplate(val label: String, val formatKey: String) {
    URL("URL", HistoryEntry.FORMAT_URL),
    TEXT("Text", HistoryEntry.FORMAT_TEXT),
    WIFI("Wi-Fi", HistoryEntry.FORMAT_WIFI),
    UPI("UPI", HistoryEntry.FORMAT_UPI),
    VCARD("vCard", HistoryEntry.FORMAT_VCARD),
    EMAIL("Email", HistoryEntry.FORMAT_EMAIL),
    SMS("SMS", HistoryEntry.FORMAT_SMS),
    PHONE("Phone", HistoryEntry.FORMAT_PHONE);

    companion object {
        val DEFAULT: QrTemplate = URL
    }
}

/** Pure helper encoding structured form inputs into standard QR payload strings. */
object QrTemplateEncoder {

    fun encodeUrl(url: String): String = url.trim()

    fun encodeText(text: String): String = text.trim()

    fun encodeWifi(
        ssid: String,
        password: String,
        authType: String,
        isHidden: Boolean
    ): String {
        val cleanSsid = ssid.trim()
        if (cleanSsid.isEmpty()) return ""
        val escapedSsid = escapeWifi(cleanSsid)
        val escapedPassword = escapeWifi(password)
        val normalizedAuth = authType.ifBlank { "WPA" }
        return buildString {
            append("WIFI:T:").append(normalizedAuth).append(';')
            append("S:").append(escapedSsid).append(';')
            if (!normalizedAuth.equals("nopass", ignoreCase = true)) {
                append("P:").append(escapedPassword).append(';')
            }
            if (isHidden) {
                append("H:true;")
            }
            append(';')
        }
    }

    fun encodeUpi(
        payeeAddress: String,
        payeeName: String,
        amount: String,
        note: String
    ): String {
        val cleanPa = payeeAddress.trim()
        if (cleanPa.isEmpty()) return ""
        val params = buildList {
            add("pa=${encodeQueryValue(cleanPa)}")
            payeeName.trim().takeIf { it.isNotEmpty() }?.let { add("pn=${encodeQueryValue(it)}") }
            amount.trim().takeIf { it.isNotEmpty() }?.let { add("am=${encodeQueryValue(it)}") }
            add("cu=INR")
            note.trim().takeIf { it.isNotEmpty() }?.let { add("tn=${encodeQueryValue(it)}") }
        }
        return "upi://pay?${params.joinToString("&")}"
    }

    fun encodeVCard(
        fullName: String,
        phone: String,
        email: String,
        organization: String,
        website: String
    ): String {
        val cleanName = fullName.trim()
        if (cleanName.isEmpty() && phone.isBlank() && email.isBlank()) return ""
        return buildString {
            appendLine("BEGIN:VCARD")
            appendLine("VERSION:3.0")
            if (cleanName.isNotEmpty()) appendLine("FN:${escapeVCard(cleanName)}")
            organization.trim().takeIf { it.isNotEmpty() }?.let { appendLine("ORG:${escapeVCard(it)}") }
            phone.trim().takeIf { it.isNotEmpty() }?.let { appendLine("TEL;TYPE=CELL:$it") }
            email.trim().takeIf { it.isNotEmpty() }?.let { appendLine("EMAIL:$it") }
            website.trim().takeIf { it.isNotEmpty() }?.let { appendLine("URL:$it") }
            append("END:VCARD")
        }
    }

    fun encodeEmail(recipient: String, subject: String, body: String): String {
        val cleanTo = recipient.trim()
        if (cleanTo.isEmpty() && subject.isBlank() && body.isBlank()) return ""
        val params = buildList {
            subject.trim().takeIf { it.isNotEmpty() }?.let { add("subject=${encodeQueryValue(it)}") }
            body.trim().takeIf { it.isNotEmpty() }?.let { add("body=${encodeQueryValue(it)}") }
        }
        return if (params.isEmpty()) {
            "mailto:$cleanTo"
        } else {
            "mailto:$cleanTo?${params.joinToString("&")}"
        }
    }

    fun encodeSms(phone: String, message: String): String {
        val cleanPhone = phone.trim()
        if (cleanPhone.isEmpty()) return ""
        return if (message.isBlank()) "smsto:$cleanPhone" else "smsto:$cleanPhone:${message.trim()}"
    }

    fun encodePhone(phone: String): String {
        val cleanPhone = phone.trim()
        return if (cleanPhone.isEmpty()) "" else "tel:$cleanPhone"
    }

    private fun escapeWifi(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace(":", "\\:")
            .replace("\"", "\\\"")

    private fun escapeVCard(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\n", "\\n")

    private fun encodeQueryValue(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
}
