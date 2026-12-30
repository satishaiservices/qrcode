package `in`.satishyadav.sanket.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Settings
import java.util.Locale

/**
 * Safely launches Implicit Intents for parsed QR payloads without UI dependencies.
 *
 * Security notes:
 * - Re-validates URLs via [SecuritySanitizer] before launching a browser Intent.
 * - Uses `ACTION_DIAL` (no `CALL_PHONE` permission needed).
 * - Uses `Intent.createChooser` for Email and UPI so users always choose the handler.
 * - For Wi-Fi, attempts [WifiNetworkSuggestion] and gracefully falls back to copying
 *   credentials to the clipboard (since Sanket intentionally omits `CHANGE_WIFI_STATE`
 *   to keep its manifest strictly CAMERA-only).
 */
object IntentLauncher {

    sealed class LaunchResult {
        data object Launched : LaunchResult()
        data class CopiedFallback(val label: String, val message: String) : LaunchResult()
        data class Blocked(val reason: String) : LaunchResult()
        data class Failed(val reason: String) : LaunchResult()
    }

    fun launch(context: Context, payload: ParsedPayload): LaunchResult = when (payload) {
        is ParsedPayload.Url -> openUrl(context, payload.url)
        is ParsedPayload.Email -> sendEmail(context, payload)
        is ParsedPayload.Sms -> sendSms(context, payload)
        is ParsedPayload.Phone -> dialPhone(context, payload)
        is ParsedPayload.VCard -> addContact(context, payload)
        is ParsedPayload.Upi -> openUpi(context, payload)
        is ParsedPayload.Wifi -> connectWifi(context, payload)
        is ParsedPayload.Barcode, is ParsedPayload.Text -> {
            copyToClipboard(context, label = payload.displayTitle, text = payload.raw)
            LaunchResult.CopiedFallback(
                label = payload.displayTitle,
                message = "Copied to clipboard."
            )
        }
    }

    fun openUrl(context: Context, rawUrl: String): LaunchResult {
        val report = SecuritySanitizer.analyzeUrl(rawUrl)
        if (!report.isAllowedForLaunch) {
            return LaunchResult.Blocked(
                report.warningMessage ?: "Blocked unsafe or unsupported URL."
            )
        }

        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(report.normalizedUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        return startActivitySafely(context, intent, "No browser app found to open this link.")
    }

    fun sendEmail(context: Context, email: ParsedPayload.Email): LaunchResult {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            if (email.recipients.isNotEmpty()) {
                putExtra(Intent.EXTRA_EMAIL, email.recipients.toTypedArray())
            }
            if (email.cc.isNotEmpty()) {
                putExtra(Intent.EXTRA_CC, email.cc.toTypedArray())
            }
            if (email.bcc.isNotEmpty()) {
                putExtra(Intent.EXTRA_BCC, email.bcc.toTypedArray())
            }
            email.subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
            email.body?.let { putExtra(Intent.EXTRA_TEXT, it) }
        }
        val chooser = Intent.createChooser(intent, "Send email")
        return startActivitySafely(context, chooser, "No email app found on this device.")
    }

    fun sendSms(context: Context, sms: ParsedPayload.Sms): LaunchResult {
        val recipientPath = sms.recipients.joinToString(",")
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(recipientPath, ",+")}"))
            .apply {
                sms.body?.let { putExtra("sms_body", it) }
            }
        return startActivitySafely(context, intent, "No SMS app found on this device.")
    }

    fun dialPhone(context: Context, phone: ParsedPayload.Phone): LaunchResult {
        if (phone.phoneNumber.isBlank()) {
            return LaunchResult.Failed("Phone number is empty.")
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone.phoneNumber, "+#*")}"))
        return startActivitySafely(context, intent, "No dialer app found on this device.")
    }

    fun addContact(context: Context, vCard: ParsedPayload.VCard): LaunchResult {
        val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE
            vCard.fullName?.let { putExtra(ContactsContract.Intents.Insert.NAME, it) }
            vCard.organization?.let { putExtra(ContactsContract.Intents.Insert.COMPANY, it) }
            vCard.title?.let { putExtra(ContactsContract.Intents.Insert.JOB_TITLE, it) }
            vCard.address?.let { putExtra(ContactsContract.Intents.Insert.POSTAL, it) }
            vCard.note?.let { putExtra(ContactsContract.Intents.Insert.NOTES, it) }

            vCard.phones.getOrNull(0)?.let { putExtra(ContactsContract.Intents.Insert.PHONE, it) }
            vCard.phones.getOrNull(1)?.let { putExtra(ContactsContract.Intents.Insert.SECONDARY_PHONE, it) }
            vCard.phones.getOrNull(2)?.let { putExtra(ContactsContract.Intents.Insert.TERTIARY_PHONE, it) }

            vCard.emails.getOrNull(0)?.let { putExtra(ContactsContract.Intents.Insert.EMAIL, it) }
            vCard.emails.getOrNull(1)?.let { putExtra(ContactsContract.Intents.Insert.SECONDARY_EMAIL, it) }
            vCard.emails.getOrNull(2)?.let { putExtra(ContactsContract.Intents.Insert.TERTIARY_EMAIL, it) }

            val websiteRows = ArrayList<ContentValues>()
            for (website in vCard.websites) {
                if (SecuritySanitizer.isLaunchableUrl(website)) {
                    websiteRows += ContentValues().apply {
                        put(
                            ContactsContract.Data.MIMETYPE,
                            ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE
                        )
                        put(ContactsContract.CommonDataKinds.Website.URL, website)
                    }
                }
            }
            if (websiteRows.isNotEmpty()) {
                putParcelableArrayListExtra(ContactsContract.Intents.Insert.DATA, websiteRows)
            }
        }
        return startActivitySafely(context, intent, "No Contacts app found on this device.")
    }

    fun openUpi(context: Context, upi: ParsedPayload.Upi): LaunchResult {
        if (!upi.raw.trim().lowercase(Locale.ROOT).startsWith("upi://pay")) {
            return LaunchResult.Blocked("Invalid UPI payment URI.")
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upi.raw.trim()))
        val chooser = Intent.createChooser(intent, "Pay with UPI app")
        return startActivitySafely(context, chooser, "No UPI app found on this device.")
    }

    /**
     * Connects to a Wi-Fi network without requiring `CHANGE_WIFI_STATE` (keeping Sanket's
     * manifest strictly CAMERA-only):
     * - On Android 11+ (API 30+), launches the system [Settings.ACTION_WIFI_ADD_NETWORKS] sheet
     *   with a [WifiNetworkSuggestion] payload so the user approves the network directly.
     * - On Android 10 (API 29), for WEP networks, or if unavailable, copies credentials to the
     *   clipboard and opens the system Wi-Fi panel as a clean fallback.
     */
    fun connectWifi(context: Context, wifi: ParsedPayload.Wifi): LaunchResult {
        if (wifi.ssid.isBlank()) {
            return LaunchResult.Failed("Wi-Fi network name (SSID) is empty.")
        }

        val auth = wifi.authType.uppercase(Locale.ROOT)
        val isSupportedBySuggestion = auth == "WPA" || auth == "WPA2" || auth == "WPA3" ||
            auth == "SAE" || auth == "NOPASS"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && isSupportedBySuggestion) {
            try {
                val builder = WifiNetworkSuggestion.Builder()
                    .setSsid(wifi.ssid)
                    .setIsHiddenSsid(wifi.isHidden)

                when (auth) {
                    "WPA", "WPA2" -> if (wifi.password.isNotEmpty()) {
                        builder.setWpa2Passphrase(wifi.password)
                    }
                    "WPA3", "SAE" -> if (wifi.password.isNotEmpty()) {
                        builder.setWpa3Passphrase(wifi.password)
                    }
                    "NOPASS" -> Unit
                }

                val bundle = Bundle().apply {
                    putParcelableArrayList(
                        Settings.EXTRA_WIFI_NETWORK_LIST,
                        arrayListOf(builder.build())
                    )
                }
                val addIntent = Intent(Settings.ACTION_WIFI_ADD_NETWORKS).apply {
                    putExtras(bundle)
                }
                if (startActivitySafely(context, addIntent, "") is LaunchResult.Launched) {
                    return LaunchResult.Launched
                }
            } catch (_: IllegalArgumentException) {
                // Invalid SSID/passphrase constraints for WifiNetworkSuggestion.
            }
        }

        val copyValue = wifi.password.ifBlank { wifi.ssid }
        val label = if (wifi.password.isNotBlank()) "Wi-Fi Password" else "Wi-Fi SSID"
        copyToClipboard(context, label = label, text = copyValue)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                startActivitySafely(
                    context = context,
                    intent = Intent(Settings.Panel.ACTION_WIFI),
                    notFoundMessage = ""
                )
            } catch (_: Exception) {
                // Fallback still succeeds with clipboard copy.
            }
        }

        return LaunchResult.CopiedFallback(
            label = label,
            message = if (wifi.password.isNotBlank()) {
                "Password copied for \"${wifi.ssid}\". Connect in Wi-Fi settings."
            } else {
                "Network name \"${wifi.ssid}\" copied. Connect in Wi-Fi settings."
            }
        )
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun startActivitySafely(
        context: Context,
        intent: Intent,
        notFoundMessage: String
    ): LaunchResult {
        if (context !is Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            LaunchResult.Launched
        } catch (_: ActivityNotFoundException) {
            LaunchResult.Failed(notFoundMessage)
        } catch (exception: SecurityException) {
            LaunchResult.Blocked(exception.message ?: "Permission denied by Android.")
        }
    }
}
