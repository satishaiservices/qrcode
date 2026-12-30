using System.Windows;
using System.Windows.Media;
using System.Windows.Threading;
using SanketQR.Models;

namespace SanketQR.Services;

/// <summary>
/// Centralized theme switching pipeline for Sanket for Windows.
///
/// Design:
/// - Maintains a single dedicated theme <see cref="ResourceDictionary"/> slot in
///   <see cref="Application.Resources"/>.<see cref="ResourceDictionary.MergedDictionaries"/>.
/// - Synchronizes non-frozen <see cref="SolidColorBrush"/> and <see cref="Color"/> keys directly
///   inside <see cref="Application.Resources"/> so every visual element (including cached tabs,
///   ControlTemplate triggers, DataTemplates, and dialogs) repaints immediately on swap.
/// - Persists ThemeMode and ColorTheme immediately through <see cref="SettingsManager"/>.
/// - Schedules zero-polling boundary transitions at 06:00 and 18:00 when in Auto mode.
/// </summary>
public sealed class ThemeManager : IDisposable
{
    private const string LightThemeMarker = "/Themes/Light";
    private const string NightThemeMarker = "/Themes/Night";

    private readonly DispatcherTimer _boundaryTimer;
    private SettingsManager? _settingsManager;
    private ResourceDictionary? _activeThemeDictionary;

    public ThemeMode CurrentMode { get; private set; } = ThemeMode.Auto;
    public AppThemePalette CurrentPalette { get; private set; } = AppThemePalette.Coffee;
    public bool IsDarkActive { get; private set; }

    public event EventHandler? ThemeChanged;

    public ThemeManager(SettingsManager? settingsManager = null)
    {
        _settingsManager = settingsManager;
        _boundaryTimer = new DispatcherTimer(DispatcherPriority.Background);
        _boundaryTimer.Tick += (_, _) =>
        {
            if (CurrentMode == ThemeMode.Auto)
            {
                Apply(CurrentMode, CurrentPalette);
            }
        };
    }

    public void AttachSettingsManager(SettingsManager settingsManager)
    {
        _settingsManager = settingsManager;
    }

    /// <summary>Persists and immediately applies a new <see cref="ThemeMode"/>.</summary>
    public void SetThemeMode(ThemeMode mode)
    {
        _settingsManager?.SetThemeMode(mode);
        Apply(mode, CurrentPalette);
    }

    /// <summary>Cycles Auto -> Day -> Night -> Auto, persists, and applies immediately.</summary>
    public void CycleThemeMode() => SetThemeMode(CurrentMode.NextMode());

    /// <summary>Persists and immediately applies a new <see cref="AppThemePalette"/>.</summary>
    public void SetColorTheme(AppThemePalette palette)
    {
        _settingsManager?.SetThemePalette(palette);
        Apply(CurrentMode, palette);
    }

    public void Apply(ThemeMode mode, AppThemePalette palette)
    {
        CurrentMode = mode;
        CurrentPalette = palette;

        var localNow = DateTime.Now;
        IsDarkActive = ThemeResolver.IsDarkTheme(mode, TimeOnly.FromDateTime(localNow));

        var app = Application.Current;
        if (app is not null)
        {
            var newDict = new ResourceDictionary
            {
                Source = new Uri(palette.GetResourceUri(IsDarkActive), UriKind.Absolute)
            };

            SwapThemeDictionarySlot(app.Resources.MergedDictionaries, newDict);
            SyncLiveBrushesAndColors(app.Resources, newDict);
        }

        ScheduleBoundaryTimer(localNow);
        ThemeChanged?.Invoke(this, EventArgs.Empty);
    }

    private void SwapThemeDictionarySlot(ICollection<ResourceDictionary> merged, ResourceDictionary newDict)
    {
        if (merged is IList<ResourceDictionary> list)
        {
            // Remove any prior theme dictionary (by reference or URI marker).
            for (var i = list.Count - 1; i >= 0; i--)
            {
                var candidate = list[i];
                var source = candidate.Source?.OriginalString;
                if (ReferenceEquals(candidate, _activeThemeDictionary) ||
                    (source is not null &&
                     (source.Contains(LightThemeMarker, StringComparison.OrdinalIgnoreCase) ||
                      source.Contains(NightThemeMarker, StringComparison.OrdinalIgnoreCase))))
                {
                    list.RemoveAt(i);
                }
            }

            list.Insert(0, newDict);
        }
        else
        {
            if (_activeThemeDictionary is not null)
            {
                merged.Remove(_activeThemeDictionary);
            }
            merged.Add(newDict);
        }

        _activeThemeDictionary = newDict;
    }

    /// <summary>
    /// Updates mutable <see cref="SolidColorBrush"/> instances in-place inside <paramref name="target"/>
    /// so every DynamicResource consumer repaints on the very next frame (even inside ControlTemplate triggers).
    /// </summary>
    private static void SyncLiveBrushesAndColors(ResourceDictionary target, ResourceDictionary source)
    {
        foreach (var key in source.Keys)
        {
            var value = source[key];
            if (value is Color newColor)
            {
                target[key] = newColor;
            }
            else if (value is SolidColorBrush newBrush)
            {
                if (target.Contains(key) && target[key] is SolidColorBrush existing && !existing.IsFrozen)
                {
                    existing.Color = newBrush.Color;
                }
                else
                {
                    target[key] = new SolidColorBrush(newBrush.Color);
                }
            }
        }
    }

    private void ScheduleBoundaryTimer(DateTime localNow)
    {
        _boundaryTimer.Stop();
        if (CurrentMode == ThemeMode.Auto)
        {
            _boundaryTimer.Interval = ThemeResolver.DelayUntilNextBoundary(localNow);
            _boundaryTimer.Start();
        }
    }

    public void Dispose()
    {
        _boundaryTimer.Stop();
    }
}
