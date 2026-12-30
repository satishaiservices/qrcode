namespace SanketQR.Models;

/// <summary>
/// Three-state theme mode controlled by the Sun / Moon / Auto ("A") toggle.
/// Default is <see cref="Auto"/>: 6:00 AM–6:00 PM = Day, 6:00 PM–6:00 AM = Night.
/// </summary>
public enum ThemeMode
{
    Auto = 0,
    Day = 1,
    Night = 2
}

public static class ThemeModeExtensions
{
    /// <summary>Cycles theme mode in order: Auto -> Day -> Night -> Auto.</summary>
    public static ThemeMode NextMode(this ThemeMode mode) => mode switch
    {
        ThemeMode.Auto => ThemeMode.Day,
        ThemeMode.Day => ThemeMode.Night,
        ThemeMode.Night => ThemeMode.Auto,
        _ => ThemeMode.Auto
    };

    public static string ToDisplayLabel(this ThemeMode mode) => mode switch
    {
        ThemeMode.Day => "Day",
        ThemeMode.Night => "Night",
        _ => "Auto (6 AM–6 PM)"
    };
}
