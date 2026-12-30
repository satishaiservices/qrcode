namespace SanketQR.Models;

/// <summary>
/// Paired Day and Night color themes selectable in Settings.
/// Default is <see cref="Coffee"/> ("Light Coffee" / "Night Coffee").
/// </summary>
public enum AppThemePalette
{
    Coffee = 0,
    SlateBlue = 1,
    ForestSage = 2,
    ClassicGray = 3
}

public static class AppThemePaletteExtensions
{
    public static string ToDisplayName(this AppThemePalette palette) => palette switch
    {
        AppThemePalette.Coffee => "Light Coffee",
        AppThemePalette.SlateBlue => "Slate Blue",
        AppThemePalette.ForestSage => "Forest Sage",
        AppThemePalette.ClassicGray => "Classic Gray",
        _ => "Light Coffee"
    };

    public static string GetVariantDisplayName(this AppThemePalette palette, bool isDark) => (palette, isDark) switch
    {
        (AppThemePalette.Coffee, false) => "Light Coffee",
        (AppThemePalette.Coffee, true) => "Night Coffee",
        (AppThemePalette.SlateBlue, false) => "Light Slate Blue",
        (AppThemePalette.SlateBlue, true) => "Night Slate Blue",
        (AppThemePalette.ForestSage, false) => "Light Forest Sage",
        (AppThemePalette.ForestSage, true) => "Night Forest Sage",
        (AppThemePalette.ClassicGray, false) => "Light Classic Gray",
        (AppThemePalette.ClassicGray, true) => "Night Classic Gray",
        _ => "Light Coffee"
    };

    public static string GetResourceUri(this AppThemePalette palette, bool isDark)
    {
        var prefix = isDark ? "Night" : "Light";
        var suffix = palette switch
        {
            AppThemePalette.Coffee => "Coffee",
            AppThemePalette.SlateBlue => "SlateBlue",
            AppThemePalette.ForestSage => "ForestSage",
            AppThemePalette.ClassicGray => "ClassicGray",
            _ => "Coffee"
        };
        return $"pack://application:,,,/SanketQR;component/Themes/{prefix}{suffix}.xaml";
    }
}
