package `in`.satishyadav.sanket.util

import java.util.Locale

/**
 * Pure-Kotlin URL and display-text sanitizer.
 *
 * Policy:
 * - Strictly allows only `http://` and `https://` for browser launches.
 * - Flags non-HTTPS (`http://`) with a warning.
 * - Flags suspicious/dangerous schemes (`javascript:`, `data:`, `file:`, `vbscript:`, `intent:`,
 *   `content:`, etc.) and deceptive authorities (userinfo `@`, punycode `xn--`, raw IP host)
 *   so the Preview Sheet can alert the user before any action.
 */
object SecuritySanitizer {

    private val SCHEME_REGEX = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):")
    private val IPV4_REGEX = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
    private val CONTROL_CHAR_REGEX = Regex("[\\u0000-\\u001F\\u007F]")
    private val UNSAFE_DISPLAY_CHAR_REGEX =
        Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F\\u202A-\\u202E\\u2066-\\u2069]")

    val DANGEROUS_SCHEMES: Set<String> = setOf(
        "javascript",
        "vbscript",
        "data",
        "file",
        "content",
        "intent",
        "blob",
        "about",
        "chrome",
        "ftp",
        "market"
    )

    data class UrlSecurityReport(
        val normalizedUrl: String,
        val scheme: String?,
        val isAllowedForLaunch: Boolean,
        val isHttps: Boolean,
        val isSuspicious: Boolean,
        val hasWarning: Boolean,
        val warningMessage: String?
    )

    /**
     * Validates and classifies a candidate URL string.
     */
    fun analyzeUrl(rawUrl: String): UrlSecurityReport {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return UrlSecurityReport(
                normalizedUrl = "",
                scheme = null,
                isAllowedForLaunch = false,
                isHttps = false,
                isSuspicious = true,
                hasWarning = true,
                warningMessage = "Empty URL."
            )
        }

        if (CONTROL_CHAR_REGEX.containsMatchIn(trimmed)) {
            return UrlSecurityReport(
                normalizedUrl = sanitizeDisplayText(trimmed),
                scheme = extractScheme(trimmed),
                isAllowedForLaunch = false,
                isHttps = false,
                isSuspicious = true,
                hasWarning = true,
                warningMessage = "URL contains disallowed control characters."
            )
        }

        val scheme = extractScheme(trimmed)
        if (scheme == null) {
            return UrlSecurityReport(
                normalizedUrl = trimmed,
                scheme = null,
                isAllowedForLaunch = false,
                isHttps = false,
                isSuspicious = false,
                hasWarning = true,
                warningMessage = "Missing URL scheme (only http:// and https:// are supported)."
            )
        }

        if (scheme in DANGEROUS_SCHEMES) {
            return UrlSecurityReport(
                normalizedUrl = trimmed,
                scheme = scheme,
                isAllowedForLaunch = false,
                isHttps = false,
                isSuspicious = true,
                hasWarning = true,
                warningMessage = "Blocked suspicious '$scheme:' link scheme."
            )
        }

        if (scheme != "http" && scheme != "https") {
            return UrlSecurityReport(
                normalizedUrl = trimmed,
                scheme = scheme,
                isAllowedForLaunch = false,
                isHttps = false,
                isSuspicious = true,
                hasWarning = true,
                warningMessage = "Unsupported URL scheme '$scheme:'. Only http:// and https:// links can be opened."
            )
        }

        val isHttps = scheme == "https"
        val afterScheme = trimmed.substring(scheme.length + 1)
        if (!afterScheme.startsWith("//")) {
            return UrlSecurityReport(
                normalizedUrl = trimmed,
                scheme = scheme,
                isAllowedForLaunch = false,
                isHttps = isHttps,
                isSuspicious = true,
                hasWarning = true,
                warningMessage = "Malformed URL authority."
            )
        }

        val authority = afterScheme.substring(2)
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')

        if (authority.isBlank()) {
            return UrlSecurityReport(
                normalizedUrl = trimmed,
                scheme = scheme,
                isAllowedForLaunch = false,
                isHttps = isHttps,
                isSuspicious = true,
                hasWarning = true,
                warningMessage = "URL is missing a destination host."
            )
        }

        val warnings = mutableListOf<String>()
        var isSuspicious = false

        if (!isHttps) {
            warnings += "Uses unencrypted HTTP instead of HTTPS."
        }

        if (authority.contains('@')) {
            isSuspicious = true
            warnings += "Contains embedded userinfo ('@'), which can mask the real destination host."
        }

        val hostPort = authority.substringAfterLast('@')
        val host = if (hostPort.startsWith("[")) {
            hostPort.substringBefore(']') + "]"
        } else {
            hostPort.substringBefore(':')
        }.lowercase(Locale.ROOT)

        if (host.isBlank()) {
            return UrlSecurityReport(
                normalizedUrl = trimmed,
                scheme = scheme,
                isAllowedForLaunch = false,
                isHttps = isHttps,
                isSuspicious = true,
                hasWarning = true,
                warningMessage = "URL host is empty or malformed."
            )
        }

        if (host.split('.').any { it.startsWith("xn--") }) {
            isSuspicious = true
            warnings += "Uses punycode international domain ('xn--'), which may spoof a lookalike site."
        }

        if (IPV4_REGEX.matches(host) || (host.startsWith("[") && host.endsWith("]"))) {
            isSuspicious = true
            warnings += "Links directly to an IP address rather than a domain name."
        }

        val hasWarning = warnings.isNotEmpty()
        return UrlSecurityReport(
            normalizedUrl = trimmed,
            scheme = scheme,
            isAllowedForLaunch = true,
            isHttps = isHttps,
            isSuspicious = isSuspicious,
            hasWarning = hasWarning,
            warningMessage = warnings.joinToString(" ").ifEmpty { null }
        )
    }

    /** Returns true if [rawUrl] uses a valid `http://` or `https://` scheme and host. */
    fun isLaunchableUrl(rawUrl: String): Boolean = analyzeUrl(rawUrl).isAllowedForLaunch

    /** Returns true if [rawUrl] is strictly `https://` with no suspicious indicators. */
    fun isStrictHttpsUrl(rawUrl: String): Boolean {
        val report = analyzeUrl(rawUrl)
        return report.isAllowedForLaunch && report.isHttps && !report.isSuspicious
    }

    /**
     * Returns true if [raw] starts with an explicit URI scheme that [SecuritySanitizer]
     * treats as a suspicious/dangerous URL scheme (e.g., `javascript:`, `data:`, `file:`).
     */
    fun hasDangerousScheme(raw: String): Boolean {
        val scheme = extractScheme(raw.trim()) ?: return false
        return scheme in DANGEROUS_SCHEMES
    }

    /** Strips invisible control and bidirectional override characters before displaying text. */
    fun sanitizeDisplayText(input: String): String =
        UNSAFE_DISPLAY_CHAR_REGEX.replace(input, "")

    internal fun extractScheme(value: String): String? =
        SCHEME_REGEX.find(value)?.groupValues?.get(1)?.lowercase(Locale.ROOT)
}
