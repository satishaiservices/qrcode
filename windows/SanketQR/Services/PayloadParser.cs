using System.Net;
using System.Text;
using SanketQR.Models;

namespace SanketQR.Services;

public enum QrTemplate
{
    Url,
    Text,
    Wifi,
    Upi,
    VCard,
    Email,
    Sms,
    Phone
}

public abstract record ParsedPayload(string Raw, string Mode, string Format, string DisplayTitle, string DisplaySubtitle)
{
    public sealed record Url(
        string Raw,
        string NormalizedUrl,
        bool IsHttps,
        bool IsSuspicious,
        bool IsAllowedForLaunch,
        bool HasWarning,
        string? WarningMessage)
        : ParsedPayload(
            Raw,
            HistoryEntry.ModeQr,
            HistoryEntry.FormatUrl,
            IsSuspicious ? "Suspicious Link" : (!IsHttps ? "Unencrypted HTTP Link" : "Website Link"),
            SecuritySanitizer.SanitizeDisplayText(NormalizedUrl));

    public sealed record Wifi(
        string Raw,
        string Ssid,
        string Password,
        string AuthType,
        bool IsHidden)
        : ParsedPayload(
            Raw,
            HistoryEntry.ModeQr,
            HistoryEntry.FormatWifi,
            string.IsNullOrWhiteSpace(Ssid) ? "Wi-Fi Network" : Ssid,
            AuthType.Equals("nopass", StringComparison.OrdinalIgnoreCase) ? "Open network" : $"{AuthType} network");

    public sealed record Upi(
        string Raw,
        string PayeeAddress,
        string? PayeeName,
        string? Amount,
        string Currency,
        string? TransactionNote,
        string? TransactionRef,
        string? MerchantCode)
        : ParsedPayload(
            Raw,
            HistoryEntry.ModeQr,
            HistoryEntry.FormatUpi,
            !string.IsNullOrWhiteSpace(PayeeName) ? PayeeName : PayeeAddress,
            !string.IsNullOrWhiteSpace(Amount) ? $"{Currency} {Amount} • {PayeeAddress}" : PayeeAddress);

    public sealed record VCard(
        string Raw,
        string? FullName,
        string? Organization,
        string? Title,
        IReadOnlyList<string> Phones,
        IReadOnlyList<string> Emails,
        IReadOnlyList<string> Websites,
        string? Address,
        string? Note)
        : ParsedPayload(
            Raw,
            HistoryEntry.ModeQr,
            HistoryEntry.FormatVCard,
            !string.IsNullOrWhiteSpace(FullName) ? FullName : (!string.IsNullOrWhiteSpace(Organization) ? Organization : "Contact Card"),
            BuildVCardSubtitle(FullName, Organization, Phones, Emails));

    public sealed record Email(
        string Raw,
        IReadOnlyList<string> Recipients,
        IReadOnlyList<string> Cc,
        IReadOnlyList<string> Bcc,
        string? Subject,
        string? Body)
        : ParsedPayload(
            Raw,
            HistoryEntry.ModeQr,
            HistoryEntry.FormatEmail,
            Recipients.Count > 0 ? string.Join(", ", Recipients) : "Email",
            !string.IsNullOrWhiteSpace(Subject) ? Subject : "Send email");

    public sealed record Sms(
        string Raw,
        IReadOnlyList<string> Recipients,
        string? Body)
        : ParsedPayload(
            Raw,
            HistoryEntry.ModeQr,
            HistoryEntry.FormatSms,
            Recipients.Count > 0 ? string.Join(", ", Recipients) : "SMS Message",
            !string.IsNullOrWhiteSpace(Body) ? Body : "Send SMS");

    public sealed record Phone(string Raw, string PhoneNumber)
        : ParsedPayload(Raw, HistoryEntry.ModeQr, HistoryEntry.FormatPhone, PhoneNumber, "Phone number");

    public sealed record Barcode(string Raw, string BarcodeFormatKey, bool IsValidFormat, string? ValidationError = null)
        : ParsedPayload(
            Raw,
            HistoryEntry.ModeBarcode,
            BarcodeFormatKey,
            Raw,
            BarcodeValidator.FromFormatKey(BarcodeFormatKey)?.ToDisplayName() ?? BarcodeFormatKey);

    public sealed record Text(string Raw)
        : ParsedPayload(Raw, HistoryEntry.ModeQr, HistoryEntry.FormatText, "Plain Text", SecuritySanitizer.SanitizeDisplayText(Raw));

    private static string BuildVCardSubtitle(string? fullName, string? org, IReadOnlyList<string> phones, IReadOnlyList<string> emails)
    {
        var parts = new List<string>(3);
        if (!string.IsNullOrWhiteSpace(org) && org != fullName) parts.Add(org);
        if (phones.Count > 0) parts.Add(phones[0]);
        if (emails.Count > 0) parts.Add(emails[0]);
        return parts.Count > 0 ? string.Join(" • ", parts) : "vCard Contact";
    }
}

/// <summary>
/// Pure offline parser for QR code payloads and 1D barcode strings (zero UI dependencies).
/// Preserves literal '+' inside mailto: and sms: URI path segments.
/// </summary>
public static class PayloadParser
{
    public static ParsedPayload Parse(string? rawContent, string? barcodeFormatHint = null)
    {
        var raw = rawContent ?? string.Empty;
        var trimmed = raw.Trim();
        if (trimmed.Length == 0)
        {
            return new ParsedPayload.Text(raw);
        }

        if (!string.IsNullOrWhiteSpace(barcodeFormatHint))
        {
            var hinted = BarcodeValidator.FromFormatKey(barcodeFormatHint);
            if (hinted.HasValue)
            {
                var result = BarcodeValidator.Validate(hinted.Value, trimmed);
                return new ParsedPayload.Barcode(trimmed, hinted.Value.ToFormatKey(), result.IsValid, result.ErrorMessage);
            }
        }

        if (trimmed.StartsWith("wifi:", StringComparison.OrdinalIgnoreCase)) return ParseWifi(trimmed);
        if (trimmed.StartsWith("upi://pay", StringComparison.OrdinalIgnoreCase)) return ParseUpi(trimmed);
        if (trimmed.StartsWith("begin:vcard", StringComparison.OrdinalIgnoreCase)) return ParseVCard(trimmed);
        if (trimmed.StartsWith("mailto:", StringComparison.OrdinalIgnoreCase)) return ParseEmail(trimmed);
        if (trimmed.StartsWith("smsto:", StringComparison.OrdinalIgnoreCase) || trimmed.StartsWith("sms:", StringComparison.OrdinalIgnoreCase)) return ParseSms(trimmed);
        if (trimmed.StartsWith("tel:", StringComparison.OrdinalIgnoreCase)) return ParsePhone(trimmed);
        if (trimmed.StartsWith("http://", StringComparison.OrdinalIgnoreCase) ||
            trimmed.StartsWith("https://", StringComparison.OrdinalIgnoreCase) ||
            SecuritySanitizer.HasDangerousScheme(trimmed))
        {
            return ParseUrl(trimmed, trimmed);
        }
        if (trimmed.StartsWith("www.", StringComparison.OrdinalIgnoreCase))
        {
            return ParseUrl("http://" + trimmed, trimmed);
        }

        return (ParsedPayload?)DetectGs1Barcode(trimmed) ?? new ParsedPayload.Text(raw);
    }

    private static ParsedPayload.Url ParseUrl(string candidateUrl, string originalRaw)
    {
        var report = SecuritySanitizer.AnalyzeUrl(candidateUrl);
        return new ParsedPayload.Url(
            originalRaw,
            report.NormalizedUrl,
            report.IsHttps,
            report.IsSuspicious,
            report.IsAllowedForLaunch,
            report.HasWarning,
            report.WarningMessage);
    }

    private static ParsedPayload.Wifi ParseWifi(string raw)
    {
        var body = raw[5..];
        var fields = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);

        foreach (var token in SplitEscaped(body, ';'))
        {
            if (token.Length == 0) continue;
            var colon = FindFirstUnescaped(token, ':');
            if (colon <= 0) continue;
            var key = token[..colon].Trim();
            var value = UnescapeWifiValue(token[(colon + 1)..]);
            fields[key] = value;
        }

        var password = fields.GetValueOrDefault("P", string.Empty);
        var auth = fields.TryGetValue("T", out var t) && !string.IsNullOrWhiteSpace(t)
            ? t.ToUpperInvariant()
            : (password.Length == 0 ? "nopass" : "WPA");
        if (auth.Equals("NOPASS", StringComparison.OrdinalIgnoreCase))
        {
            auth = "nopass";
        }
        var hidden = fields.TryGetValue("H", out var h) && h.Equals("true", StringComparison.OrdinalIgnoreCase);

        return new ParsedPayload.Wifi(raw, fields.GetValueOrDefault("S", string.Empty), password, auth, hidden);
    }

    private static ParsedPayload.Upi ParseUpi(string raw)
    {
        var qIndex = raw.IndexOf('?');
        var query = qIndex >= 0 ? raw[(qIndex + 1)..] : string.Empty;
        var p = ParseQueryParams(query);

        return new ParsedPayload.Upi(
            Raw: raw,
            PayeeAddress: p.GetValueOrDefault("pa", string.Empty),
            PayeeName: NonEmpty(p.GetValueOrDefault("pn")),
            Amount: NonEmpty(p.GetValueOrDefault("am")),
            Currency: NonEmpty(p.GetValueOrDefault("cu")) ?? "INR",
            TransactionNote: NonEmpty(p.GetValueOrDefault("tn")),
            TransactionRef: NonEmpty(p.GetValueOrDefault("tr")),
            MerchantCode: NonEmpty(p.GetValueOrDefault("mc")));
    }

    private static ParsedPayload.VCard ParseVCard(string raw)
    {
        var unfolded = raw
            .Replace("\r\n ", string.Empty)
            .Replace("\r\n\t", string.Empty)
            .Replace("\n ", string.Empty)
            .Replace("\n\t", string.Empty);

        string? fullName = null, structuredName = null, org = null, title = null, address = null, note = null;
        var phones = new List<string>();
        var emails = new List<string>();
        var websites = new List<string>();

        foreach (var line in unfolded.Split(['\r', '\n'], StringSplitOptions.RemoveEmptyEntries))
        {
            var trimmed = line.Trim();
            var colon = trimmed.IndexOf(':');
            if (colon <= 0) continue;

            var keyPart = trimmed[..colon];
            var semi = keyPart.IndexOf(';');
            var key = (semi >= 0 ? keyPart[..semi] : keyPart).ToUpperInvariant();
            var value = UnescapeVCardValue(trimmed[(colon + 1)..].Trim());
            if (value.Length == 0) continue;

            switch (key)
            {
                case "FN":
                    fullName = value;
                    break;
                case "N":
                    var parts = value.Split(';');
                    var family = parts.Length > 0 ? parts[0].Trim() : string.Empty;
                    var given = parts.Length > 1 ? parts[1].Trim() : string.Empty;
                    var middle = parts.Length > 2 ? parts[2].Trim() : string.Empty;
                    var combined = string.Join(" ", new[] { given, middle, family }.Where(s => s.Length > 0));
                    if (combined.Length > 0) structuredName = combined;
                    break;
                case "ORG":
                    org = value.Split(';').Select(s => s.Trim()).FirstOrDefault(s => s.Length > 0);
                    break;
                case "TITLE":
                    title = value;
                    break;
                case "TEL":
                    phones.Add(value);
                    break;
                case "EMAIL":
                    emails.Add(value);
                    break;
                case "URL":
                    websites.Add(value);
                    break;
                case "ADR":
                    var formatted = string.Join(", ", value.Split(';').Select(s => s.Trim()).Where(s => s.Length > 0));
                    if (formatted.Length > 0) address = formatted;
                    break;
                case "NOTE":
                    note = value;
                    break;
            }
        }

        return new ParsedPayload.VCard(raw, fullName ?? structuredName, org, title, phones, emails, websites, address, note);
    }

    private static ParsedPayload.Email ParseEmail(string raw)
    {
        var after = raw[7..];
        var q = after.IndexOf('?');
        var addressPart = q >= 0 ? after[..q] : after;
        var queryPart = q >= 0 ? after[(q + 1)..] : string.Empty;
        var p = ParseQueryParams(queryPart);

        var recipients = SplitCsv(PercentDecodeSafe(addressPart));
        if (p.TryGetValue("to", out var extraTo))
        {
            recipients.AddRange(SplitCsv(extraTo));
        }

        return new ParsedPayload.Email(
            raw,
            recipients.Distinct(StringComparer.OrdinalIgnoreCase).ToList(),
            p.TryGetValue("cc", out var cc) ? SplitCsv(cc) : [],
            p.TryGetValue("bcc", out var bcc) ? SplitCsv(bcc) : [],
            NonEmpty(p.GetValueOrDefault("subject")),
            NonEmpty(p.GetValueOrDefault("body")));
    }

    private static ParsedPayload.Sms ParseSms(string raw)
    {
        if (raw.StartsWith("smsto:", StringComparison.OrdinalIgnoreCase))
        {
            var after = raw[6..];
            var colon = after.IndexOf(':');
            var recipients = colon >= 0 ? after[..colon] : after;
            var body = colon >= 0 ? after[(colon + 1)..] : null;
            return new ParsedPayload.Sms(raw, SplitCsv(recipients), NonEmpty(body));
        }
        else
        {
            var after = raw[4..];
            var q = after.IndexOf('?');
            var recipients = q >= 0 ? after[..q] : after;
            var query = q >= 0 ? after[(q + 1)..] : string.Empty;
            var p = ParseQueryParams(query);
            return new ParsedPayload.Sms(raw, SplitCsv(PercentDecodeSafe(recipients)), NonEmpty(p.GetValueOrDefault("body")));
        }
    }

    private static ParsedPayload.Phone ParsePhone(string raw)
    {
        var after = raw[4..];
        var semi = after.IndexOf(';');
        var number = (semi >= 0 ? after[..semi] : after).Trim();
        return new ParsedPayload.Phone(raw, number);
    }

    private static ParsedPayload.Barcode? DetectGs1Barcode(string candidate)
    {
        if (!candidate.All(char.IsAsciiDigit)) return null;
        var format = candidate.Length switch
        {
            13 => BarcodeValidator.BarcodeType.Ean13,
            12 => BarcodeValidator.BarcodeType.UpcA,
            8 => BarcodeValidator.BarcodeType.Ean8,
            _ => (BarcodeValidator.BarcodeType?)null
        };
        if (format is null) return null;
        return BarcodeValidator.IsCompleteValidGs1(format.Value, candidate)
            ? new ParsedPayload.Barcode(candidate, format.Value.ToFormatKey(), true)
            : null;
    }

    private static List<string> SplitEscaped(string input, char delimiter)
    {
        var parts = new List<string>();
        var current = new StringBuilder();
        var escaped = false;

        foreach (var ch in input)
        {
            if (escaped)
            {
                current.Append('\\').Append(ch);
                escaped = false;
            }
            else if (ch == '\\')
            {
                escaped = true;
            }
            else if (ch == delimiter)
            {
                parts.Add(current.ToString());
                current.Clear();
            }
            else
            {
                current.Append(ch);
            }
        }

        if (escaped) current.Append('\\');
        if (current.Length > 0) parts.Add(current.ToString());
        return parts;
    }

    private static int FindFirstUnescaped(string input, char target)
    {
        var escaped = false;
        for (var i = 0; i < input.Length; i++)
        {
            var ch = input[i];
            if (escaped) escaped = false;
            else if (ch == '\\') escaped = true;
            else if (ch == target) return i;
        }
        return -1;
    }

    private static string UnescapeWifiValue(string value)
    {
        var sb = new StringBuilder(value.Length);
        for (var i = 0; i < value.Length; i++)
        {
            if (value[i] == '\\' && i + 1 < value.Length)
            {
                sb.Append(value[++i]);
            }
            else
            {
                sb.Append(value[i]);
            }
        }
        return sb.ToString();
    }

    private static string UnescapeVCardValue(string value) =>
        value.Replace("\\n", "\n")
             .Replace("\\N", "\n")
             .Replace("\\,", ",")
             .Replace("\\;", ";")
             .Replace("\\\\", "\\");

    private static Dictionary<string, string> ParseQueryParams(string query)
    {
        var map = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
        if (string.IsNullOrWhiteSpace(query)) return map;

        foreach (var pair in query.Split('&', StringSplitOptions.RemoveEmptyEntries))
        {
            var eq = pair.IndexOf('=');
            var key = eq >= 0 ? pair[..eq] : pair;
            var val = eq >= 0 ? pair[(eq + 1)..] : string.Empty;
            map[QueryDecodeSafe(key)] = QueryDecodeSafe(val);
        }
        return map;
    }

    private static List<string> SplitCsv(string input) =>
        input.Split(',', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries).ToList();

    /// <summary>Decodes %XX sequences in URI paths without turning literal '+' into a space.</summary>
    private static string PercentDecodeSafe(string value)
    {
        try
        {
            return Uri.UnescapeDataString(value);
        }
        catch (UriFormatException)
        {
            return value;
        }
    }

    private static string QueryDecodeSafe(string value)
    {
        try
        {
            return WebUtility.UrlDecode(value);
        }
        catch
        {
            return value;
        }
    }

    private static string? NonEmpty(string? value) =>
        string.IsNullOrEmpty(value) ? null : value;
}

/// <summary>Encodes structured QR template fields into standard QR payload strings.</summary>
public static class QrTemplateEncoder
{
    public static string EncodeWifi(string ssid, string password, string authType, bool isHidden)
    {
        var cleanSsid = (ssid ?? string.Empty).Trim();
        if (cleanSsid.Length == 0) return string.Empty;
        var auth = string.IsNullOrWhiteSpace(authType) ? "WPA" : authType.Trim();

        var sb = new StringBuilder();
        sb.Append("WIFI:T:").Append(auth).Append(';');
        sb.Append("S:").Append(EscapeWifi(cleanSsid)).Append(';');
        if (!auth.Equals("nopass", StringComparison.OrdinalIgnoreCase))
        {
            sb.Append("P:").Append(EscapeWifi(password ?? string.Empty)).Append(';');
        }
        if (isHidden) sb.Append("H:true;");
        sb.Append(';');
        return sb.ToString();
    }

    public static string EncodeUpi(string payeeAddress, string? payeeName, string? amount, string? note)
    {
        var pa = (payeeAddress ?? string.Empty).Trim();
        if (pa.Length == 0) return string.Empty;

        var parts = new List<string> { $"pa={Uri.EscapeDataString(pa)}" };
        if (!string.IsNullOrWhiteSpace(payeeName)) parts.Add($"pn={Uri.EscapeDataString(payeeName.Trim())}");
        if (!string.IsNullOrWhiteSpace(amount)) parts.Add($"am={Uri.EscapeDataString(amount.Trim())}");
        parts.Add("cu=INR");
        if (!string.IsNullOrWhiteSpace(note)) parts.Add($"tn={Uri.EscapeDataString(note.Trim())}");
        return "upi://pay?" + string.Join("&", parts);
    }

    public static string EncodeVCard(string? fullName, string? phone, string? email, string? org, string? website)
    {
        var name = (fullName ?? string.Empty).Trim();
        if (name.Length == 0 && string.IsNullOrWhiteSpace(phone) && string.IsNullOrWhiteSpace(email)) return string.Empty;

        var sb = new StringBuilder();
        sb.AppendLine("BEGIN:VCARD");
        sb.AppendLine("VERSION:3.0");
        if (name.Length > 0) sb.AppendLine($"FN:{EscapeVCard(name)}");
        if (!string.IsNullOrWhiteSpace(org)) sb.AppendLine($"ORG:{EscapeVCard(org.Trim())}");
        if (!string.IsNullOrWhiteSpace(phone)) sb.AppendLine($"TEL;TYPE=CELL:{phone.Trim()}");
        if (!string.IsNullOrWhiteSpace(email)) sb.AppendLine($"EMAIL:{email.Trim()}");
        if (!string.IsNullOrWhiteSpace(website)) sb.AppendLine($"URL:{website.Trim()}");
        sb.Append("END:VCARD");
        return sb.ToString();
    }

    public static string EncodeEmail(string? recipient, string? subject, string? body)
    {
        var to = (recipient ?? string.Empty).Trim();
        if (to.Length == 0 && string.IsNullOrWhiteSpace(subject) && string.IsNullOrWhiteSpace(body)) return string.Empty;

        var parts = new List<string>();
        if (!string.IsNullOrWhiteSpace(subject)) parts.Add($"subject={Uri.EscapeDataString(subject.Trim())}");
        if (!string.IsNullOrWhiteSpace(body)) parts.Add($"body={Uri.EscapeDataString(body.Trim())}");
        return parts.Count == 0 ? $"mailto:{to}" : $"mailto:{to}?{string.Join("&", parts)}";
    }

    public static string EncodeSms(string? phone, string? message)
    {
        var clean = (phone ?? string.Empty).Trim();
        if (clean.Length == 0) return string.Empty;
        return string.IsNullOrWhiteSpace(message) ? $"smsto:{clean}" : $"smsto:{clean}:{message.Trim()}";
    }

    public static string EncodePhone(string? phone)
    {
        var clean = (phone ?? string.Empty).Trim();
        return clean.Length == 0 ? string.Empty : $"tel:{clean}";
    }

    private static string EscapeWifi(string value) =>
        value.Replace("\\", "\\\\").Replace(";", "\\;").Replace(",", "\\,").Replace(":", "\\:").Replace("\"", "\\\"");

    private static string EscapeVCard(string value) =>
        value.Replace("\\", "\\\\").Replace(";", "\\;").Replace(",", "\\,").Replace("\n", "\\n");
}
