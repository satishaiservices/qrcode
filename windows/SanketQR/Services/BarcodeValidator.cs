using System.Text.RegularExpressions;
using SanketQR.Models;

namespace SanketQR.Services;

/// <summary>
/// Pure 1D barcode validator and GS1 Mod-10 check-digit calculator (zero UI dependencies).
/// </summary>
public static partial class BarcodeValidator
{
    public enum BarcodeType
    {
        Ean13,
        UpcA,
        Ean8,
        Code128,
        Code39,
        Itf
    }

    public sealed record ValidationResult(
        BarcodeType Format,
        bool IsValid,
        string NormalizedContent,
        int? CheckDigit = null,
        string? ErrorMessage = null);

    public static string ToFormatKey(this BarcodeType format) => format switch
    {
        BarcodeType.Ean13 => HistoryEntry.FormatEan13,
        BarcodeType.UpcA => HistoryEntry.FormatUpcA,
        BarcodeType.Ean8 => HistoryEntry.FormatEan8,
        BarcodeType.Code128 => HistoryEntry.FormatCode128,
        BarcodeType.Code39 => HistoryEntry.FormatCode39,
        BarcodeType.Itf => HistoryEntry.FormatItf,
        _ => HistoryEntry.FormatCode128
    };

    public static string ToDisplayName(this BarcodeType format) => format switch
    {
        BarcodeType.Ean13 => "EAN-13",
        BarcodeType.UpcA => "UPC-A",
        BarcodeType.Ean8 => "EAN-8",
        BarcodeType.Code128 => "Code 128",
        BarcodeType.Code39 => "Code 39",
        BarcodeType.Itf => "ITF",
        _ => format.ToString()
    };

    public static BarcodeType? FromFormatKey(string? key) => key?.Trim().ToUpperInvariant() switch
    {
        HistoryEntry.FormatEan13 or "EAN-13" => BarcodeType.Ean13,
        HistoryEntry.FormatUpcA or "UPC-A" => BarcodeType.UpcA,
        HistoryEntry.FormatEan8 or "EAN-8" => BarcodeType.Ean8,
        HistoryEntry.FormatCode128 or "CODE-128" or "CODE 128" => BarcodeType.Code128,
        HistoryEntry.FormatCode39 or "CODE-39" or "CODE 39" => BarcodeType.Code39,
        HistoryEntry.FormatItf => BarcodeType.Itf,
        _ => null
    };

    public static ValidationResult? Validate(string? formatKey, string input)
    {
        var parsed = FromFormatKey(formatKey);
        return parsed.HasValue ? Validate(parsed.Value, input) : null;
    }

    public static ValidationResult Validate(BarcodeType format, string input)
    {
        var trimmed = (input ?? string.Empty).Trim();
        return format switch
        {
            BarcodeType.Ean13 => ValidateGs1(BarcodeType.Ean13, trimmed, 12, CalculateEan13CheckDigit),
            BarcodeType.UpcA => ValidateGs1(BarcodeType.UpcA, trimmed, 11, CalculateUpcACheckDigit),
            BarcodeType.Ean8 => ValidateGs1(BarcodeType.Ean8, trimmed, 7, CalculateEan8CheckDigit),
            BarcodeType.Code128 => ValidateCode128(trimmed),
            BarcodeType.Code39 => ValidateCode39(trimmed),
            BarcodeType.Itf => ValidateItf(trimmed),
            _ => new ValidationResult(format, false, trimmed, ErrorMessage: "Unsupported barcode format.")
        };
    }

    /// <summary>EAN-13 GS1 Mod-10 check digit (weights alternate 1, 3 from left to right).</summary>
    public static int CalculateEan13CheckDigit(string data12)
    {
        if (data12 is null || data12.Length != 12 || !DigitsOnlyRegex().IsMatch(data12))
        {
            throw new ArgumentException("EAN-13 check digit calculation requires exactly 12 digits.", nameof(data12));
        }

        var sum = 0;
        for (var i = 0; i < 12; i++)
        {
            sum += (data12[i] - '0') * (i % 2 == 0 ? 1 : 3);
        }

        return (10 - (sum % 10)) % 10;
    }

    /// <summary>UPC-A GS1 Mod-10 check digit (weights alternate 3, 1 from left to right).</summary>
    public static int CalculateUpcACheckDigit(string data11)
    {
        if (data11 is null || data11.Length != 11 || !DigitsOnlyRegex().IsMatch(data11))
        {
            throw new ArgumentException("UPC-A check digit calculation requires exactly 11 digits.", nameof(data11));
        }

        var sum = 0;
        for (var i = 0; i < 11; i++)
        {
            sum += (data11[i] - '0') * (i % 2 == 0 ? 3 : 1);
        }

        return (10 - (sum % 10)) % 10;
    }

    /// <summary>EAN-8 GS1 Mod-10 check digit (weights alternate 3, 1 from left to right).</summary>
    public static int CalculateEan8CheckDigit(string data7)
    {
        if (data7 is null || data7.Length != 7 || !DigitsOnlyRegex().IsMatch(data7))
        {
            throw new ArgumentException("EAN-8 check digit calculation requires exactly 7 digits.", nameof(data7));
        }

        var sum = 0;
        for (var i = 0; i < 7; i++)
        {
            sum += (data7[i] - '0') * (i % 2 == 0 ? 3 : 1);
        }

        return (10 - (sum % 10)) % 10;
    }

    public static bool IsCompleteValidGs1(BarcodeType format, string digits)
    {
        if (string.IsNullOrEmpty(digits) || !DigitsOnlyRegex().IsMatch(digits))
        {
            return false;
        }

        return format switch
        {
            BarcodeType.Ean13 => digits.Length == 13 && (digits[12] - '0') == CalculateEan13CheckDigit(digits[..12]),
            BarcodeType.UpcA => digits.Length == 12 && (digits[11] - '0') == CalculateUpcACheckDigit(digits[..11]),
            BarcodeType.Ean8 => digits.Length == 8 && (digits[7] - '0') == CalculateEan8CheckDigit(digits[..7]),
            _ => false
        };
    }

    private static ValidationResult ValidateGs1(
        BarcodeType format,
        string value,
        int dataLength,
        Func<string, int> calculator)
    {
        var fullLength = dataLength + 1;
        var name = format.ToDisplayName();

        if (value.Length == 0)
        {
            return new ValidationResult(format, false, string.Empty,
                ErrorMessage: $"{name} requires {dataLength} or {fullLength} digits.");
        }

        if (!DigitsOnlyRegex().IsMatch(value))
        {
            return new ValidationResult(format, false, value,
                ErrorMessage: $"{name} must contain digits (0–9) only.");
        }

        if (value.Length == dataLength)
        {
            var check = calculator(value);
            return new ValidationResult(format, true, value + check, CheckDigit: check);
        }

        if (value.Length == fullLength)
        {
            var expected = calculator(value[..dataLength]);
            var actual = value[dataLength] - '0';
            return actual == expected
                ? new ValidationResult(format, true, value, CheckDigit: expected)
                : new ValidationResult(format, false, value, CheckDigit: expected,
                    ErrorMessage: $"Invalid {name} check digit: expected {expected}, got {actual}.");
        }

        return new ValidationResult(format, false, value,
            ErrorMessage: $"{name} requires {dataLength} digits (auto check digit) or {fullLength} digits.");
    }

    private static ValidationResult ValidateCode128(string value)
    {
        if (value.Length == 0)
        {
            return new ValidationResult(BarcodeType.Code128, false, string.Empty,
                ErrorMessage: "Code 128 content cannot be empty.");
        }

        return Code128Regex().IsMatch(value)
            ? new ValidationResult(BarcodeType.Code128, true, value)
            : new ValidationResult(BarcodeType.Code128, false, value,
                ErrorMessage: "Code 128 supports printable ASCII characters only.");
    }

    private static ValidationResult ValidateCode39(string value)
    {
        if (value.Length == 0)
        {
            return new ValidationResult(BarcodeType.Code39, false, string.Empty,
                ErrorMessage: "Code 39 content cannot be empty.");
        }

        return Code39Regex().IsMatch(value)
            ? new ValidationResult(BarcodeType.Code39, true, value)
            : new ValidationResult(BarcodeType.Code39, false, value,
                ErrorMessage: "Code 39 allows uppercase A–Z, digits 0–9, and symbols (- . space $ / + %).");
    }

    private static ValidationResult ValidateItf(string value)
    {
        if (value.Length == 0)
        {
            return new ValidationResult(BarcodeType.Itf, false, string.Empty,
                ErrorMessage: "ITF content cannot be empty.");
        }

        if (!DigitsOnlyRegex().IsMatch(value))
        {
            return new ValidationResult(BarcodeType.Itf, false, value,
                ErrorMessage: "ITF must contain digits (0–9) only.");
        }

        return value.Length % 2 == 0
            ? new ValidationResult(BarcodeType.Itf, true, value)
            : new ValidationResult(BarcodeType.Itf, false, value,
                ErrorMessage: $"ITF requires an even number of digits (got {value.Length}).");
    }

    [GeneratedRegex(@"^\d+$")]
    private static partial Regex DigitsOnlyRegex();

    [GeneratedRegex(@"^[\x20-\x7E]+$")]
    private static partial Regex Code128Regex();

    [GeneratedRegex(@"^[A-Z0-9\-. $/+%]+$")]
    private static partial Regex Code39Regex();
}
