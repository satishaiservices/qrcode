using System.ComponentModel;
using System.Windows;
using System.Windows.Input;
using SanketQR.Models;
using SanketQR.Services;
using SanketQR.Views;

namespace SanketQR;

public partial class MainWindow : Window
{
    private readonly SettingsManager _settingsManager;
    private readonly ThemeManager _themeManager;
    private readonly HistoryRepository _historyRepository;

    private readonly GenerateView _generateView;
    private readonly ScanView _scanView;
    private readonly SettingsView _settingsView;

    public MainWindow()
    {
        InitializeComponent();

        var app = (App)Application.Current;
        _settingsManager = app.SettingsManager;
        _themeManager = app.ThemeManager;
        _historyRepository = app.HistoryRepository;

        _generateView = new GenerateView(_settingsManager, _historyRepository);
        _scanView = new ScanView(_settingsManager, _historyRepository);
        _settingsView = new SettingsView(_settingsManager, _themeManager, _historyRepository);

        _generateView.HistoryUpdated += (_, _) => _settingsView.RefreshHistory();
        _scanView.HistoryUpdated += (_, _) => _settingsView.RefreshHistory();
        _settingsView.ReopenRequested += (_, entry) =>
        {
            _generateView.LoadFromHistory(entry);
            NavGenerateRadio.IsChecked = true;
        };

        _themeManager.ThemeChanged += (_, _) =>
        {
            UpdateThemeUi();
            _settingsView.SyncFromSettings();
        };
        UpdateThemeUi();

        // Default launch screen: Generate
        PageHost.Content = _generateView;
    }

    private void OnNavChanged(object sender, RoutedEventArgs e)
    {
        if (_generateView is null || _scanView is null || _settingsView is null)
        {
            return;
        }

        // Always stop webcam immediately when leaving the Scan screen.
        if (NavScanRadio.IsChecked != true)
        {
            _scanView.StopCamera();
        }

        if (NavGenerateRadio.IsChecked == true)
        {
            PageHost.Content = _generateView;
        }
        else if (NavScanRadio.IsChecked == true)
        {
            PageHost.Content = _scanView;
        }
        else if (NavSettingsRadio.IsChecked == true)
        {
            _settingsView.SyncFromSettings();
            _settingsView.RefreshHistory();
            PageHost.Content = _settingsView;
        }
    }

    private void OnCycleThemeClick(object sender, RoutedEventArgs e)
    {
        _themeManager.CycleThemeMode();
    }

    private void OnAboutClick(object sender, RoutedEventArgs e)
    {
        var dialog = new AboutDialog { Owner = this };
        dialog.ShowDialog();
    }

    private async void OnWindowPreviewKeyDown(object sender, KeyEventArgs e)
    {
        if (e.Key == Key.V &&
            (Keyboard.Modifiers & ModifierKeys.Control) == ModifierKeys.Control &&
            NavScanRadio.IsChecked == true &&
            Clipboard.ContainsImage())
        {
            e.Handled = true;
            await _scanView.PasteFromClipboardAsync();
        }
    }

    private void OnWindowClosing(object? sender, CancelEventArgs e)
    {
        _scanView.StopCamera();
    }

    private void UpdateThemeUi()
    {
        var mode = _themeManager.CurrentMode;
        var variant = _themeManager.CurrentPalette.GetVariantDisplayName(_themeManager.IsDarkActive);
        ThemeToggleGlyph.Text = mode switch
        {
            ThemeMode.Day => "☀",
            ThemeMode.Night => "☾",
            _ => "A"
        };
        ThemeToggleButton.ToolTip = $"{variant} ({mode.ToDisplayLabel()}) — click to cycle";
    }
}
