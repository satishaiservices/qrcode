using System.Windows;
using System.Windows.Threading;
using SanketQR.Models;

namespace SanketQR.Services;

/// <summary>
/// Dynamically swaps WPF ResourceDictionaries for the active Day/Night palette
/// and schedules automatic 6:00 AM / 6:00 PM transitions when in <see cref="ThemeMode.Auto"/>.
/// </summary>
public sealed class ThemeManager : IDisposable
{
    private const string ThemeDictionaryMarker = "/Themes/Light";
    private const string NightThemeDictionaryMarker = "/Themes/Night";

    private readonly DispatcherTimer _boundaryTimer;
    private ResourceDictionary? _activeThemeDictionary;

    public ThemeMode CurrentMode { get; private set; } = ThemeMode.Auto;
    public AppThemePalette CurrentPalette { get; private set; } = AppThemePalette.Coffee;
    public bool IsDarkActive { get; private set; }

    public event EventHandler? ThemeChanged;

    public ThemeManager()
    {
        _boundaryTimer = new DispatcherTimer(DispatcherPriority.Background);
        _boundaryTimer.Tick += (_, _) =>
        {
            if (CurrentMode == ThemeMode.Auto)
            {
                Apply(CurrentMode, CurrentPalette);
            }
        };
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
            var merged = app.Resources.MergedDictionaries;
            var newDict = new ResourceDictionary
            {
                Source = new Uri(palette.GetResourceUri(IsDarkActive), UriKind.Absolute)
            };

            // Remove previous active palette dictionary cleanly before adding the replacement.
            if (_activeThemeDictionary is not null)
            {
                merged.Remove(_activeThemeDictionary);
            }
            else
            {
                for (var i = merged.Count - 1; i >= 0; i--)
                {
                    var source = merged[i].Source?.OriginalString;
                    if (source is not null &&
                        (source.Contains(ThemeDictionaryMarker, StringComparison.OrdinalIgnoreCase) ||
                         source.Contains(NightThemeDictionaryMarker, StringComparison.OrdinalIgnoreCase)))
                    {
                        merged.RemoveAt(i);
                    }
                }
            }

            merged.Insert(0, newDict);
            _activeThemeDictionary = newDict;
        }

        ScheduleBoundaryTimer(localNow);
        ThemeChanged?.Invoke(this, EventArgs.Empty);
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
