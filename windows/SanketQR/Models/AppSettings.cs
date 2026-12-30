using System.Text.Json.Serialization;
using System.Text.RegularExpressions;

namespace SanketQR.Models;

/// <summary>
/// Persisted desktop configuration stored in %LocalAppData%\SanketQR\settings.json.
/// </summary>
public sealed partial class AppSettings
{
    public const int MaxRecentColors = 10;

    [JsonConverter(typeof(JsonStringEnumConverter))]
    public ThemeMode ThemeMode { get; set; } = ThemeMode.Auto;

    [JsonConverter(typeof(JsonStringEnumConverter))]
    public AppThemePalette ThemePalette { get; set; } = AppThemePalette.Coffee;

    /// <summary>Up to 10 most-recently-used #RRGGBB hex color strings for the color picker.</summary>
    public List<string> RecentColors { get; set; } = new();

    public bool SaveHistory { get; set; } = true;
    public bool AutoCopyOnScan { get; set; } = false;
    public bool PreviewLinksBeforeOpening { get; set; } = true;
    public bool ShowBarcodeNumbersBelow { get; set; } = true;
    public int DefaultExportSizePx { get; set; } = 512;

    /// <summary>
    /// Validates, normalizes to uppercase #RRGGBB, deduplicates (most-recent-first),
    /// and caps <see cref="RecentColors"/> to <see cref="MaxRecentColors"/> entries.
    /// </summary>
    public void AddRecentColor(string hexColor)
    {
        var normalized = NormalizeHexColor(hexColor);
        if (normalized is null)
        {
            return;
        }

        RecentColors.RemoveAll(c => string.Equals(c, normalized, StringComparison.OrdinalIgnoreCase));
        RecentColors.Insert(0, normalized);

        if (RecentColors.Count > MaxRecentColors)
        {
            RecentColors.RemoveRange(MaxRecentColors, RecentColors.Count - MaxRecentColors);
        }
    }

    /// <summary>Sanitizes loaded settings against corrupt or out-of-range values.</summary>
    public void Normalize()
    {
        if (!Enum.IsDefined(ThemeMode))
        {
            ThemeMode = ThemeMode.Auto;
        }

        if (!Enum.IsDefined(ThemePalette))
        {
            ThemePalette = AppThemePalette.Coffee;
        }

        DefaultExportSizePx = Math.Clamp(DefaultExportSizePx, 256, 4096);

        var cleaned = new List<string>(MaxRecentColors);
        if (RecentColors is not null)
        {
            foreach (var raw in RecentColors)
            {
                var normalized = NormalizeHexColor(raw);
                if (normalized is not null && !cleaned.Contains(normalized, StringComparer.OrdinalIgnoreCase))
                {
                    cleaned.Add(normalized);
                    if (cleaned.Count >= MaxRecentColors)
                    {
                        break;
                    }
                }
            }
        }

        RecentColors = cleaned;
    }

    public static string? NormalizeHexColor(string? raw)
    {
        if (string.IsNullOrWhiteSpace(raw))
        {
            return null;
        }

        var trimmed = raw.Trim();
        if (!trimmed.StartsWith('#'))
        {
            trimmed = "#" + trimmed;
        }

        return HexRgbRegex().IsMatch(trimmed) ? trimmed.ToUpperInvariant() : null;
    }

    [GeneratedRegex("^#[0-9A-Fa-f]{6}$")]
    private static partial Regex HexRgbRegex();
}
