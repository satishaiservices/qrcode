using System.Diagnostics;
using System.Text.RegularExpressions;

namespace SanketQR.Services;

/// <summary>
/// Strict URL validator, display-text sanitizer, and confirmed-launch helper for Windows.
/// Allows ONLY http:// and https:// for browser launches, explicitly blocking javascript:,
/// file:, cmd:, powershell:, and other dangerous desktop/browser schemes.
/// </summary>
public static partial class SecuritySanitizer
{
    public static readonly IReadOnlySet<string> DangerousSchemes = new HashSet<string>(StringComparer.OrdinalIgnoreCase)
    {
        "javascript",
        "vbscript",
        "data",
        "file",
        "cmd",
        "powershell",
        "pwsh",
        "shell",
        "ms-msdt",
        "ms-appinstaller",
        "ms-settings",
        "search-ms",
        "content",
        "intent",
        "ftp",
        "blob",
        "about",
        "chrome",
        "edge"
    };

    public sealed record UrlSecurityReport(
        string NormalizedUrl,
        string? Scheme,
        bool IsAllowedForLaunch,
        bool IsHttps,
        bool IsSuspicious,
        bool HasWarning,
        string? WarningMessage);

    public static UrlSecurityReport AnalyzeUrl(string? rawUrl)
    {
        var trimmed = (rawUrl ?? string.Empty).Trim();
        if (trimmed.Length == 0)
        {
            return new UrlSecurityReport(string.Empty, null, false, false, true, true, "Empty URL.");
        }

        if (ControlCharRegex().IsMatch(trimmed))
        {
            return new UrlSecurityReport(
                SanitizeDisplayText(trimmed),
                ExtractScheme(trimmed),
                false,
                false,
                true,
                true,
                "URL contains disallowed control characters.");
        }

        var scheme = ExtractScheme(trimmed);
        if (scheme is null)
        {
            return new UrlSecurityReport(
                trimmed,
                null,
                false,
                false,
                false,
                true,
                "Missing URL scheme (only http:// and https:// are supported).");
        }

        if (DangerousSchemes.Contains(scheme))
        {
            return new UrlSecurityReport(
                trimmed,
                scheme,
                false,
                false,
                true,
                true,
                $"Blocked dangerous '{scheme}:' link scheme.");
        }

        if (scheme is not ("http" or "https"))
        {
            return new UrlSecurityReport(
                trimmed,
                scheme,
                false,
                false,
                true,
                true,
                $"Unsupported URL scheme '{scheme}:'. Only http:// and https:// links can be opened.");
        }

        var isHttps = scheme == "https";
        var afterScheme = trimmed[(scheme.Length + 1)..];
        if (!afterScheme.StartsWith("//", StringComparison.Ordinal))
        {
            return new UrlSecurityReport(trimmed, scheme, false, isHttps, true, true, "Malformed URL authority.");
        }

        var remainder = afterScheme[2..];
        var sepIndex = remainder.IndexOfAny(['/', '?', '#']);
        var authority = sepIndex >= 0 ? remainder[..sepIndex] : remainder;

        if (string.IsNullOrWhiteSpace(authority))
        {
            return new UrlSecurityReport(trimmed, scheme, false, isHttps, true, true, "URL is missing a destination host.");
        }

        var warnings = new List<string>();
        var isSuspicious = false;

        if (!isHttps)
        {
            warnings.Add("Uses unencrypted HTTP instead of HTTPS.");
        }

        if (authority.Contains('@'))
        {
            isSuspicious = true;
            warnings.Add("Contains embedded userinfo ('@'), which can mask the real destination host.");
        }

        var hostPort = authority.Contains('@') ? authority[(authority.LastIndexOf('@') + 1)..] : authority;
        var host = hostPort.StartsWith('[')
            ? hostPort.Split(']')[0] + "]"
            : hostPort.Split(':')[0];
        host = host.ToLowerInvariant();

        if (string.IsNullOrWhiteSpace(host))
        {
            return new UrlSecurityReport(trimmed, scheme, false, isHttps, true, true, "URL host is empty or malformed.");
        }

        if (host.Split('.').Any(label => label.StartsWith("xn--", StringComparison.Ordinal)))
        {
            isSuspicious = true;
            warnings.Add("Uses punycode international domain ('xn--'), which may spoof a lookalike site.");
        }

        if (Ipv4Regex().IsMatch(host) || (host.StartsWith('[') && host.EndsWith(']')))
        {
            isSuspicious = true;
            warnings.Add("Links directly to an IP address rather than a domain name.");
        }

        return new UrlSecurityReport(
            NormalizedUrl: trimmed,
            Scheme: scheme,
            IsAllowedForLaunch: true,
            IsHttps: isHttps,
            IsSuspicious: isSuspicious,
            HasWarning: warnings.Count > 0,
            WarningMessage: warnings.Count > 0 ? string.Join(" ", warnings) : null);
    }

    public static bool IsLaunchableUrl(string? rawUrl) => AnalyzeUrl(rawUrl).IsAllowedForLaunch;

    public static bool HasDangerousScheme(string? raw)
    {
        var scheme = ExtractScheme((raw ?? string.Empty).Trim());
        return scheme is not null && DangerousSchemes.Contains(scheme);
    }

    public static string SanitizeDisplayText(string? input) =>
        string.IsNullOrEmpty(input) ? string.Empty : UnsafeDisplayCharRegex().Replace(input, string.Empty);

    /// <summary>
    /// Launches an http:// or https:// URL ONLY after strict re-validation and explicit user confirmation.
    /// </summary>
    public static bool TryLaunchConfirmedUrl(string rawUrl, out string? errorMessage)
    {
        var report = AnalyzeUrl(rawUrl);
        if (!report.IsAllowedForLaunch)
        {
            errorMessage = report.WarningMessage ?? "Blocked unsafe URL.";
            return false;
        }

        return TryShellLaunch(report.NormalizedUrl, out errorMessage);
    }

    /// <summary>
    /// Launches a confirmed mailto:, tel:, smsto:, sms:, or upi://pay URI safely via shell execute.
    /// </summary>
    public static bool TryLaunchConfirmedUri(string rawUri, out string? errorMessage)
    {
        var trimmed = (rawUri ?? string.Empty).Trim();
        var scheme = ExtractScheme(trimmed);
        if (scheme is "http" or "https")
        {
            return TryLaunchConfirmedUrl(trimmed, out errorMessage);
        }

        if (scheme is not ("mailto" or "tel" or "smsto" or "sms" or "upi"))
        {
            errorMessage = $"Blocked unsupported or unsafe URI scheme '{scheme ?? "(none)"}'.";
            return false;
        }

        if (scheme == "upi" && !trimmed.StartsWith("upi://pay", StringComparison.OrdinalIgnoreCase))
        {
            errorMessage = "Only upi://pay URIs are allowed.";
            return false;
        }

        if (ControlCharRegex().IsMatch(trimmed))
        {
            errorMessage = "URI contains disallowed control characters.";
            return false;
        }

        return TryShellLaunch(trimmed, out errorMessage);
    }

    private static bool TryShellLaunch(string target, out string? errorMessage)
    {
        try
        {
            Process.Start(new ProcessStartInfo(target) { UseShellExecute = true });
            errorMessage = null;
            return true;
        }
        catch (Exception ex)
        {
            errorMessage = ex.Message;
            return false;
        }
    }

    internal static string? ExtractScheme(string value)
    {
        var match = SchemeRegex().Match(value);
        return match.Success ? match.Groups[1].Value.ToLowerInvariant() : null;
    }

    [GeneratedRegex(@"^([a-zA-Z][a-zA-Z0-9+.-]*):")]
    private static partial Regex SchemeRegex();

    [GeneratedRegex(@"^\d{1,3}(\.\d{1,3}){3}$")]
    private static partial Regex Ipv4Regex();

    [GeneratedRegex(@"[\u0000-\u001F\u007F]")]
    private static partial Regex ControlCharRegex();

    [GeneratedRegex(@"[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F\u202A-\u202E\u2066-\u2069]")]
    private static partial Regex UnsafeDisplayCharRegex();
}
