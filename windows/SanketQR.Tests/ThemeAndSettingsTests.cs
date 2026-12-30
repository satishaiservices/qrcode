using System.IO;
using SanketQR.Models;
using SanketQR.Services;
using Xunit;

namespace SanketQR.Tests;

public sealed class ThemeAndSettingsTests : IDisposable
{
    private readonly string _tempDir;
    private readonly string _settingsPath;

    public ThemeAndSettingsTests()
    {
        _tempDir = Path.Combine(Path.GetTempPath(), "SanketQRTests_" + Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(_tempDir);
        _settingsPath = Path.Combine(_tempDir, "settings.json");
    }

    public void Dispose()
    {
        if (Directory.Exists(_tempDir))
        {
            Directory.Delete(_tempDir, recursive: true);
        }
    }

    [Fact]
    public void ExplicitDayAndNightModesIgnoreClockTime()
    {
        Assert.False(ThemeResolver.IsDarkTheme(ThemeMode.Day, new TimeOnly(2, 0)));
        Assert.False(ThemeResolver.IsDarkTheme(ThemeMode.Day, new TimeOnly(22, 30)));
        Assert.True(ThemeResolver.IsDarkTheme(ThemeMode.Night, new TimeOnly(12, 0)));
        Assert.True(ThemeResolver.IsDarkTheme(ThemeMode.Night, new TimeOnly(6, 0)));
    }

    [Theory]
    [InlineData(6, 0, false)]
    [InlineData(12, 0, false)]
    [InlineData(17, 59, false)]
    [InlineData(18, 0, true)]
    [InlineData(23, 59, true)]
    [InlineData(0, 0, true)]
    [InlineData(5, 59, true)]
    public void AutoModeFollows6AmTo6PmSchedule(int hour, int minute, bool expectedDark)
    {
        Assert.Equal(expectedDark, ThemeResolver.IsDarkTheme(ThemeMode.Auto, new TimeOnly(hour, minute)));
    }

    [Fact]
    public void DelayUntilNextBoundaryIsExact()
    {
        Assert.Equal(TimeSpan.FromMinutes(30), ThemeResolver.DelayUntilNextBoundary(new DateTime(2026, 12, 30, 5, 30, 0)));
        Assert.Equal(TimeSpan.FromHours(1), ThemeResolver.DelayUntilNextBoundary(new DateTime(2026, 12, 30, 17, 0, 0)));
        Assert.Equal(TimeSpan.FromHours(7), ThemeResolver.DelayUntilNextBoundary(new DateTime(2026, 12, 30, 23, 0, 0)));
    }

    [Fact]
    public void ThemeModeCyclesAutoDayNightAuto()
    {
        Assert.Equal(ThemeMode.Day, ThemeMode.Auto.NextMode());
        Assert.Equal(ThemeMode.Night, ThemeMode.Day.NextMode());
        Assert.Equal(ThemeMode.Auto, ThemeMode.Night.NextMode());
    }

    [Fact]
    public void RecentColorsDeduplicatesValidatesAndCapsAtTen()
    {
        var settings = new AppSettings();
        settings.AddRecentColor("not-a-color");
        Assert.Empty(settings.RecentColors);

        for (var i = 0; i < 12; i++)
        {
            settings.AddRecentColor($"#{i:X2}0000");
        }

        Assert.Equal(AppSettings.MaxRecentColors, settings.RecentColors.Count);
        Assert.Equal("#0B0000", settings.RecentColors[0]);
        Assert.DoesNotContain("#000000", settings.RecentColors);

        // Re-adding existing color moves it to front without duplicating
        settings.AddRecentColor("050000");
        Assert.Equal(AppSettings.MaxRecentColors, settings.RecentColors.Count);
        Assert.Equal("#050000", settings.RecentColors[0]);
    }

    [Fact]
    public void SettingsManagerRoundTripsAndHandlesCorruptJson()
    {
        var manager = new SettingsManager(_settingsPath);
        manager.SetThemeMode(ThemeMode.Night);
        manager.SetThemePalette(AppThemePalette.ForestSage);
        manager.AddRecentColor("#6f4e37");

        var reloaded = new SettingsManager(_settingsPath);
        Assert.Equal(ThemeMode.Night, reloaded.Current.ThemeMode);
        Assert.Equal(AppThemePalette.ForestSage, reloaded.Current.ThemePalette);
        Assert.Equal(new[] { "#6F4E37" }, reloaded.Current.RecentColors);

        // Corrupt JSON gracefully falls back to defaults
        File.WriteAllText(_settingsPath, "{ broken json !!!");
        var fallback = new SettingsManager(_settingsPath);
        Assert.Equal(ThemeMode.Auto, fallback.Current.ThemeMode);
        Assert.Equal(AppThemePalette.Coffee, fallback.Current.ThemePalette);
    }

    [Fact]
    public void ThemeManager_PersistsModeAndColorThemeAndFiresChangeEvent()
    {
        var settings = new SettingsManager(_settingsPath);
        using var themeManager = new ThemeManager(settings);
        var eventsFired = 0;
        themeManager.ThemeChanged += (_, _) => eventsFired++;

        themeManager.SetThemeMode(ThemeMode.Day);
        Assert.Equal(ThemeMode.Day, themeManager.CurrentMode);
        Assert.False(themeManager.IsDarkActive);

        themeManager.SetColorTheme(AppThemePalette.SlateBlue);
        Assert.Equal(AppThemePalette.SlateBlue, themeManager.CurrentPalette);

        themeManager.CycleThemeMode();
        Assert.Equal(ThemeMode.Night, themeManager.CurrentMode);
        Assert.True(themeManager.IsDarkActive);

        var reloaded = new SettingsManager(_settingsPath);
        Assert.Equal(ThemeMode.Night, reloaded.Current.ThemeMode);
        Assert.Equal(AppThemePalette.SlateBlue, reloaded.Current.ThemePalette);
        Assert.Equal(3, eventsFired);
    }
}
