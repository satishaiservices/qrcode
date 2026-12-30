using System.Windows;
using System.Windows.Controls;
using SanketQR.Models;
using SanketQR.Services;

namespace SanketQR.Views;

public partial class SettingsView : UserControl
{
    private readonly SettingsManager _settingsManager;
    private readonly ThemeManager _themeManager;
    private readonly HistoryRepository _historyRepository;

    private string _activeFilter = "All";
    private bool _isSyncingUi;

    public event EventHandler<HistoryEntry>? ReopenRequested;

    public SettingsView(SettingsManager settingsManager, ThemeManager themeManager, HistoryRepository historyRepository)
    {
        _settingsManager = settingsManager;
        _themeManager = themeManager;
        _historyRepository = historyRepository;

        InitializeComponent();
        SyncFromSettings();
        RefreshHistory();
    }

    public void SyncFromSettings()
    {
        _isSyncingUi = true;
        var s = _settingsManager.Current;

        ModeAutoRadio.IsChecked = s.ThemeMode == ThemeMode.Auto;
        ModeDayRadio.IsChecked = s.ThemeMode == ThemeMode.Day;
        ModeNightRadio.IsChecked = s.ThemeMode == ThemeMode.Night;

        UpdatePaletteCard(PalCoffeeBtn, PalCoffeeCheck, s.ThemePalette == AppThemePalette.Coffee);
        UpdatePaletteCard(PalSlateBtn, PalSlateCheck, s.ThemePalette == AppThemePalette.SlateBlue);
        UpdatePaletteCard(PalForestBtn, PalForestCheck, s.ThemePalette == AppThemePalette.ForestSage);
        UpdatePaletteCard(PalGrayBtn, PalGrayCheck, s.ThemePalette == AppThemePalette.ClassicGray);

        AutoCopyCheck.IsChecked = s.AutoCopyOnScan;
        PreviewLinksCheck.IsChecked = s.PreviewLinksBeforeOpening;
        SaveHistoryCheck.IsChecked = s.SaveHistory;
        _isSyncingUi = false;
    }

    private static void UpdatePaletteCard(Button card, TextBlock checkmark, bool isSelected)
    {
        if (isSelected)
        {
            card.SetResourceReference(BackgroundProperty, "PrimaryContainerBrush");
            card.SetResourceReference(BorderBrushProperty, "PrimaryBrush");
            card.SetResourceReference(ForegroundProperty, "OnPrimaryContainerBrush");
            card.BorderThickness = new Thickness(2);
            checkmark.Visibility = Visibility.Visible;
        }
        else
        {
            card.SetResourceReference(BackgroundProperty, "BgBrush");
            card.SetResourceReference(BorderBrushProperty, "BorderBrushToken");
            card.SetResourceReference(ForegroundProperty, "OnSurfaceBrush");
            card.BorderThickness = new Thickness(1);
            checkmark.Visibility = Visibility.Collapsed;
        }
    }

    public void RefreshHistory()
    {
        var (direction, mode) = _activeFilter switch
        {
            "Generated" => (HistoryEntry.DirectionGenerated, (string?)null),
            "Scanned" => (HistoryEntry.DirectionScanned, (string?)null),
            "QR" => ((string?)null, HistoryEntry.ModeQr),
            "Barcode" => ((string?)null, HistoryEntry.ModeBarcode),
            _ => ((string?)null, (string?)null)
        };

        var items = _historyRepository.SearchAndFilter(SearchBox.Text, direction, mode);
        HistoryListBox.ItemsSource = items;
        EmptyHistoryText.Visibility = items.Count == 0 ? Visibility.Visible : Visibility.Collapsed;
    }

    private void OnThemeModeClick(object sender, RoutedEventArgs e)
    {
        if (_isSyncingUi || sender is not RadioButton { Tag: string tag }) return;
        if (Enum.TryParse<ThemeMode>(tag, out var mode))
        {
            _themeManager.SetThemeMode(mode);
            SyncFromSettings();
        }
    }

    private void OnPaletteCardClick(object sender, RoutedEventArgs e)
    {
        if (_isSyncingUi || sender is not Button { Tag: string tag }) return;
        if (Enum.TryParse<AppThemePalette>(tag, out var palette))
        {
            _themeManager.SetColorTheme(palette);
            SyncFromSettings();
        }
    }

    private void OnBehaviorChanged(object sender, RoutedEventArgs e)
    {
        if (_isSyncingUi) return;
        _settingsManager.Update(s =>
        {
            s.AutoCopyOnScan = AutoCopyCheck.IsChecked == true;
            s.PreviewLinksBeforeOpening = PreviewLinksCheck.IsChecked == true;
            s.SaveHistory = SaveHistoryCheck.IsChecked == true;
        });
    }

    private void OnSearchChanged(object sender, TextChangedEventArgs e) => RefreshHistory();

    private void OnFilterChanged(object sender, RoutedEventArgs e)
    {
        if (sender is RadioButton { Tag: string tag })
        {
            _activeFilter = tag;
            if (IsLoaded) RefreshHistory();
        }
    }

    private void OnCopyEntryClick(object sender, RoutedEventArgs e)
    {
        if (sender is Button { Tag: HistoryEntry entry })
        {
            Clipboard.SetText(entry.RawContent);
        }
    }

    private void OnReopenEntryClick(object sender, RoutedEventArgs e)
    {
        if (sender is Button { Tag: HistoryEntry entry })
        {
            ReopenRequested?.Invoke(this, entry);
        }
    }

    private void OnDeleteEntryClick(object sender, RoutedEventArgs e)
    {
        if (sender is Button { Tag: HistoryEntry entry })
        {
            _historyRepository.DeleteById(entry.Id);
            RefreshHistory();
        }
    }

    private void OnClearAllClick(object sender, RoutedEventArgs e)
    {
        var confirm = MessageBox.Show(
            Window.GetWindow(this),
            "Permanently delete all local scan and generation history records?",
            "Clear All History",
            MessageBoxButton.YesNo,
            MessageBoxImage.Warning);

        if (confirm == MessageBoxResult.Yes)
        {
            _historyRepository.ClearAll();
            RefreshHistory();
        }
    }
}
