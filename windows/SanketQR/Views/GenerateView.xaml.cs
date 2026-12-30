using System.Diagnostics;
using System.IO;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.Windows.Threading;
using Microsoft.Win32;
using SanketQR.Controls;
using SanketQR.Models;
using SanketQR.Services;

namespace SanketQR.Views;

public partial class GenerateView : UserControl
{
    private static readonly int[] ResolutionSteps = [256, 512, 768, 800, 1024, 1536, 2048, 3072, 4096];
    private static readonly string[] PresetSwatches = ["#000000", "#6F4E37", "#2C1E16", "#355C7D", "#3F6A4E", "#8C1D18", "#4A4A4A"];

    private readonly SettingsManager _settingsManager;
    private readonly HistoryRepository _historyRepository;
    private readonly DispatcherTimer _debounceTimer;

    private bool _isQrMode = true;
    private QrTemplate _selectedTemplate = QrTemplate.Url;
    private QrEcLevel _ecLevel = QrEcLevel.M;
    private BarcodeValidator.BarcodeType _barcodeFormat = BarcodeValidator.BarcodeType.Ean13;
    private ExportFormat _exportFormat = ExportFormat.Png;
    private string _fgColorHex = "#000000";
    private string _bgColorHex = "#FFFFFF";
    private int _exportSizePx = 512;
    private string? _lastSavedFilePath;
    private BitmapSource? _currentPreviewSource;
    private bool _isInitialized;

    public event EventHandler? HistoryUpdated;

    public GenerateView(SettingsManager settingsManager, HistoryRepository historyRepository)
    {
        _settingsManager = settingsManager;
        _historyRepository = historyRepository;

        InitializeComponent();

        _debounceTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(160) };
        _debounceTimer.Tick += async (_, _) =>
        {
            _debounceTimer.Stop();
            await RefreshPreviewAsync();
        };

        BuildQuickSwatches();
        _exportSizePx = Math.Clamp(_settingsManager.Current.DefaultExportSizePx, 256, 4096);
        ResolutionSlider.Value = _exportSizePx;
        ShowBarcodeNumbersCheck.IsChecked = _settingsManager.Current.ShowBarcodeNumbersBelow;
        _isInitialized = true;
        UpdateLabels();
        UpdateExportModeUi();
    }

    /// <summary>Loads a saved History entry back into the generator for instant editing/re-export.</summary>
    public void LoadFromHistory(HistoryEntry entry)
    {
        if (entry.Mode == HistoryEntry.ModeBarcode)
        {
            ModeBarcodeRadio.IsChecked = true;
            var fmt = BarcodeValidator.FromFormatKey(entry.Format) ?? BarcodeValidator.BarcodeType.Ean13;
            _barcodeFormat = fmt;
            (fmt switch
            {
                BarcodeValidator.BarcodeType.Ean13 => FmtEan13,
                BarcodeValidator.BarcodeType.UpcA => FmtUpcA,
                BarcodeValidator.BarcodeType.Ean8 => FmtEan8,
                BarcodeValidator.BarcodeType.Code128 => FmtCode128,
                BarcodeValidator.BarcodeType.Code39 => FmtCode39,
                BarcodeValidator.BarcodeType.Itf => FmtItf,
                _ => FmtEan13
            }).IsChecked = true;
            BarcodeValueBox.Text = entry.RawContent;
        }
        else
        {
            ModeQrRadio.IsChecked = true;
            var parsed = PayloadParser.Parse(entry.RawContent);
            switch (parsed)
            {
                case ParsedPayload.Url url:
                    TplUrl.IsChecked = true;
                    UrlBox.Text = url.Raw;
                    break;
                case ParsedPayload.Wifi wifi:
                    TplWifi.IsChecked = true;
                    WifiSsidBox.Text = wifi.Ssid;
                    WifiPasswordBox.Text = wifi.Password;
                    WifiHiddenCheck.IsChecked = wifi.IsHidden;
                    break;
                case ParsedPayload.Upi upi:
                    TplUpi.IsChecked = true;
                    UpiVpaBox.Text = upi.PayeeAddress;
                    UpiNameBox.Text = upi.PayeeName ?? string.Empty;
                    UpiAmountBox.Text = upi.Amount ?? string.Empty;
                    UpiNoteBox.Text = upi.TransactionNote ?? string.Empty;
                    break;
                case ParsedPayload.VCard card:
                    TplVCard.IsChecked = true;
                    VCardNameBox.Text = card.FullName ?? string.Empty;
                    VCardOrgBox.Text = card.Organization ?? string.Empty;
                    VCardPhoneBox.Text = card.Phones.FirstOrDefault() ?? string.Empty;
                    VCardEmailBox.Text = card.Emails.FirstOrDefault() ?? string.Empty;
                    VCardWebsiteBox.Text = card.Websites.FirstOrDefault() ?? string.Empty;
                    break;
                case ParsedPayload.Email email:
                    TplEmail.IsChecked = true;
                    EmailToBox.Text = string.Join(", ", email.Recipients);
                    EmailSubjectBox.Text = email.Subject ?? string.Empty;
                    EmailBodyBox.Text = email.Body ?? string.Empty;
                    break;
                case ParsedPayload.Sms sms:
                    TplSms.IsChecked = true;
                    SmsPhoneBox.Text = string.Join(", ", sms.Recipients);
                    SmsBodyBox.Text = sms.Body ?? string.Empty;
                    break;
                case ParsedPayload.Phone phone:
                    TplPhone.IsChecked = true;
                    PhoneBox.Text = phone.PhoneNumber;
                    break;
                default:
                    TplText.IsChecked = true;
                    PlainTextBox.Text = entry.RawContent;
                    break;
            }
        }

        SchedulePreview();
    }

    private void BuildQuickSwatches()
    {
        QuickSwatchesPanel.Children.Clear();
        foreach (var hex in PresetSwatches)
        {
            if (!ColorParser.TryParseColor(hex, out var parsed)) continue;
            var btn = new Button
            {
                Width = 24,
                Height = 24,
                Margin = new Thickness(0, 0, 6, 4),
                Cursor = Cursors.Hand,
                ToolTip = hex,
                Background = new SolidColorBrush(Color.FromRgb(parsed.R, parsed.G, parsed.B)),
                BorderThickness = new Thickness(1)
            };
            btn.SetResourceReference(BorderBrushProperty, "BorderBrushToken");
            btn.Click += (_, _) =>
            {
                _fgColorHex = hex;
                UpdateColorSwatches();
                _settingsManager.AddRecentColor(hex);
                SchedulePreview();
            };
            QuickSwatchesPanel.Children.Add(btn);
        }
    }

    private void UpdateColorSwatches()
    {
        if (ColorParser.TryParseColor(_fgColorHex, out var fg))
        {
            FgSwatch.Background = new SolidColorBrush(Color.FromRgb(fg.R, fg.G, fg.B));
        }
        FgHexText.Text = _fgColorHex;

        if (ColorParser.TryParseColor(_bgColorHex, out var bg))
        {
            BgSwatch.Background = new SolidColorBrush(Color.FromRgb(bg.R, bg.G, bg.B));
        }
        BgHexText.Text = _bgColorHex;
    }

    private void OnModeChanged(object sender, RoutedEventArgs e)
    {
        if (!_isInitialized) return;
        _isQrMode = ModeQrRadio.IsChecked == true;
        QrPanel.Visibility = _isQrMode ? Visibility.Visible : Visibility.Collapsed;
        BarcodePanel.Visibility = _isQrMode ? Visibility.Collapsed : Visibility.Visible;
        UpdateLabels();
        SchedulePreview();
    }

    private void OnTemplateChanged(object sender, RoutedEventArgs e)
    {
        if (!_isInitialized || sender is not RadioButton { Tag: string tag }) return;
        if (!Enum.TryParse<QrTemplate>(tag, out var tpl)) return;
        _selectedTemplate = tpl;

        InputUrlPanel.Visibility = tpl == QrTemplate.Url ? Visibility.Visible : Visibility.Collapsed;
        InputTextPanel.Visibility = tpl == QrTemplate.Text ? Visibility.Visible : Visibility.Collapsed;
        InputWifiPanel.Visibility = tpl == QrTemplate.Wifi ? Visibility.Visible : Visibility.Collapsed;
        InputUpiPanel.Visibility = tpl == QrTemplate.Upi ? Visibility.Visible : Visibility.Collapsed;
        InputVCardPanel.Visibility = tpl == QrTemplate.VCard ? Visibility.Visible : Visibility.Collapsed;
        InputEmailPanel.Visibility = tpl == QrTemplate.Email ? Visibility.Visible : Visibility.Collapsed;
        InputSmsPanel.Visibility = tpl == QrTemplate.Sms ? Visibility.Visible : Visibility.Collapsed;
        InputPhonePanel.Visibility = tpl == QrTemplate.Phone ? Visibility.Visible : Visibility.Collapsed;
        SchedulePreview();
    }

    private void OnInsertHttpsClick(object sender, RoutedEventArgs e)
    {
        if (!UrlBox.Text.StartsWith("https://", StringComparison.OrdinalIgnoreCase))
        {
            var stripped = UrlBox.Text.Trim();
            if (stripped.StartsWith("http://", StringComparison.OrdinalIgnoreCase))
            {
                stripped = stripped[7..];
            }
            UrlBox.Text = "https://" + stripped;
            UrlBox.CaretIndex = UrlBox.Text.Length;
        }
    }

    private void OnInsertWwwClick(object sender, RoutedEventArgs e)
    {
        if (!UrlBox.Text.Contains("www.", StringComparison.OrdinalIgnoreCase))
        {
            var stripped = UrlBox.Text.Trim();
            if (stripped.StartsWith("https://", StringComparison.OrdinalIgnoreCase)) stripped = stripped[8..];
            else if (stripped.StartsWith("http://", StringComparison.OrdinalIgnoreCase)) stripped = stripped[7..];
            UrlBox.Text = "https://www." + stripped;
            UrlBox.CaretIndex = UrlBox.Text.Length;
        }
    }

    private void OnWifiAuthChanged(object sender, SelectionChangedEventArgs e)
    {
        if (!_isInitialized) return;
        var auth = (WifiAuthCombo.SelectedItem as ComboBoxItem)?.Content?.ToString() ?? "WPA";
        WifiPasswordBox.IsEnabled = !auth.Equals("nopass", StringComparison.OrdinalIgnoreCase);
        SchedulePreview();
    }

    private void OnEcLevelChanged(object sender, RoutedEventArgs e)
    {
        if (!_isInitialized || sender is not RadioButton { Tag: string tag }) return;
        if (Enum.TryParse<QrEcLevel>(tag, out var level))
        {
            _ecLevel = level;
            SchedulePreview();
        }
    }

    private void OnBarcodeFormatChanged(object sender, RoutedEventArgs e)
    {
        if (!_isInitialized || sender is not RadioButton { Tag: string tag }) return;
        if (Enum.TryParse<BarcodeValidator.BarcodeType>(tag, out var fmt))
        {
            _barcodeFormat = fmt;
            SchedulePreview();
        }
    }

    private void OnMarginSliderChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        if (!_isInitialized) return;
        MarginLabel.Text = $"{(int)Math.Round(MarginSlider.Value)} modules";
        SchedulePreview();
    }

    private void OnResolutionSliderChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        if (!_isInitialized) return;
        _exportSizePx = SnapResolution((int)Math.Round(ResolutionSlider.Value));
        UpdateLabels();
    }

    private void OnExportFormatChanged(object sender, RoutedEventArgs e)
    {
        if (!_isInitialized || sender is not RadioButton { Tag: string tag }) return;
        if (Enum.TryParse<ExportFormat>(tag, out var fmt))
        {
            _exportFormat = fmt;
            UpdateExportModeUi();
            SchedulePreview();
        }
    }

    private void OnTransparencyChanged(object sender, RoutedEventArgs e)
    {
        if (!_isInitialized) return;
        UpdateExportModeUi();
        SchedulePreview();
    }

    private void OnInputChanged(object sender, TextChangedEventArgs e)
    {
        if (!_isInitialized) return;
        SchedulePreview();
    }

    private void OnInputCheckChanged(object sender, RoutedEventArgs e)
    {
        if (!_isInitialized) return;
        if (sender == ShowBarcodeNumbersCheck)
        {
            _settingsManager.Update(s => s.ShowBarcodeNumbersBelow = ShowBarcodeNumbersCheck.IsChecked == true);
        }
        SchedulePreview();
    }

    private void OnPickForegroundClick(object sender, RoutedEventArgs e)
    {
        var picker = new DesktopColorPicker(_fgColorHex, _settingsManager, "Foreground Color")
        {
            Owner = Window.GetWindow(this)
        };
        if (picker.ShowDialog() == true)
        {
            _fgColorHex = picker.SelectedHexColor;
            UpdateColorSwatches();
            SchedulePreview();
        }
    }

    private void OnPickBackgroundClick(object sender, RoutedEventArgs e)
    {
        var picker = new DesktopColorPicker(_bgColorHex, _settingsManager, "Background Color")
        {
            Owner = Window.GetWindow(this)
        };
        if (picker.ShowDialog() == true)
        {
            _bgColorHex = picker.SelectedHexColor;
            UpdateColorSwatches();
            SchedulePreview();
        }
    }

    private bool EffectiveTransparent => _exportFormat switch
    {
        ExportFormat.Svg => TransparentCheck.IsChecked == true,
        ExportFormat.Jpeg => false,
        _ => TransparentCheck.IsChecked == true
    };

    private void UpdateExportModeUi()
    {
        var isJpeg = _exportFormat == ExportFormat.Jpeg;
        TransparentCheck.IsEnabled = !isJpeg;
        BgColorButton.IsEnabled = !EffectiveTransparent;

        if (isJpeg)
        {
            ExportNoteText.Text = "JPEG always uses a solid background color.";
            ExportNoteText.Visibility = Visibility.Visible;
        }
        else if (_exportFormat == ExportFormat.Svg)
        {
            ExportNoteText.Text = "SVG exports infinitely sharp vector XML.";
            ExportNoteText.Visibility = Visibility.Visible;
        }
        else
        {
            ExportNoteText.Visibility = Visibility.Collapsed;
        }

        PreviewSurfaceBorder.SetResourceReference(
            Border.BackgroundProperty,
            EffectiveTransparent ? "CheckerboardBrush" : "BgBrush");
        UpdateLabels();
    }

    private void UpdateLabels()
    {
        if (_exportFormat == ExportFormat.Svg)
        {
            ResolutionLabel.Text = "Vector (∞)";
        }
        else if (_isQrMode)
        {
            ResolutionLabel.Text = $"{_exportSizePx} × {_exportSizePx} px";
        }
        else
        {
            var h = Math.Clamp((int)Math.Round(_exportSizePx * 0.4), BarcodeGenerationOptions.MinHeightPx, BarcodeGenerationOptions.MaxHeightPx);
            ResolutionLabel.Text = $"{_exportSizePx} × {h} px";
        }
    }

    private void SchedulePreview()
    {
        _debounceTimer.Stop();
        _debounceTimer.Start();
    }

    private string BuildCurrentQrPayload() => _selectedTemplate switch
    {
        QrTemplate.Url => UrlBox.Text.Trim(),
        QrTemplate.Text => PlainTextBox.Text.Trim(),
        QrTemplate.Wifi => QrTemplateEncoder.EncodeWifi(
            WifiSsidBox.Text,
            WifiPasswordBox.Text,
            (WifiAuthCombo.SelectedItem as ComboBoxItem)?.Content?.ToString() ?? "WPA",
            WifiHiddenCheck.IsChecked == true),
        QrTemplate.Upi => QrTemplateEncoder.EncodeUpi(UpiVpaBox.Text, UpiNameBox.Text, UpiAmountBox.Text, UpiNoteBox.Text),
        QrTemplate.VCard => QrTemplateEncoder.EncodeVCard(VCardNameBox.Text, VCardPhoneBox.Text, VCardEmailBox.Text, VCardOrgBox.Text, VCardWebsiteBox.Text),
        QrTemplate.Email => QrTemplateEncoder.EncodeEmail(EmailToBox.Text, EmailSubjectBox.Text, EmailBodyBox.Text),
        QrTemplate.Sms => QrTemplateEncoder.EncodeSms(SmsPhoneBox.Text, SmsBodyBox.Text),
        QrTemplate.Phone => QrTemplateEncoder.EncodePhone(PhoneBox.Text),
        _ => string.Empty
    };

    private async Task RefreshPreviewAsync()
    {
        StatusText.Text = string.Empty;

        if (_isQrMode)
        {
            var payload = BuildCurrentQrPayload();
            if (string.IsNullOrWhiteSpace(payload))
            {
                ClearPreview("Enter details on the left to preview your QR code");
                return;
            }

            try
            {
                var options = new QrGenerationOptions(
                    ErrorCorrection: _ecLevel,
                    QuietZoneMargin: (int)Math.Round(MarginSlider.Value),
                    SizePx: 512,
                    ForegroundColor: _fgColorHex,
                    BackgroundColor: _bgColorHex,
                    TransparentBackground: EffectiveTransparent);

                using var bitmap = await CodeGeneratorService.GenerateQrBitmapAsync(payload, options);
                var frozen = CodeGeneratorService.ToFrozenBitmapSource(bitmap);
                SetPreview(frozen);
            }
            catch (Exception ex)
            {
                ClearPreview(ex.Message);
            }
        }
        else
        {
            var raw = BarcodeValueBox.Text.Trim();
            if (_barcodeFormat == BarcodeValidator.BarcodeType.Code39)
            {
                raw = raw.ToUpperInvariant();
            }

            var validation = BarcodeValidator.Validate(_barcodeFormat, raw);
            if (string.IsNullOrEmpty(raw))
            {
                BarcodeValidationText.SetResourceReference(TextBlock.ForegroundProperty, "OnSurfaceMutedBrush");
                BarcodeValidationText.Text = _barcodeFormat switch
                {
                    BarcodeValidator.BarcodeType.Ean13 => "0 / 12 digits (13th check digit auto-calculated)",
                    BarcodeValidator.BarcodeType.UpcA => "0 / 11 digits (12th check digit auto-calculated)",
                    BarcodeValidator.BarcodeType.Ean8 => "0 / 7 digits (8th check digit auto-calculated)",
                    BarcodeValidator.BarcodeType.Itf => "Even number of digits only",
                    BarcodeValidator.BarcodeType.Code39 => "Uppercase A–Z, digits 0–9, symbols - . space $ / + %",
                    _ => "Variable-length printable ASCII"
                };
                ClearPreview($"Enter {_barcodeFormat.ToDisplayName()} data to preview");
                return;
            }

            if (!validation.IsValid)
            {
                BarcodeValidationText.SetResourceReference(TextBlock.ForegroundProperty, "ErrorBrush");
                BarcodeValidationText.Text = validation.ErrorMessage ?? "Invalid barcode value.";
                ClearPreview(validation.ErrorMessage ?? "Invalid barcode value.");
                return;
            }

            BarcodeValidationText.SetResourceReference(TextBlock.ForegroundProperty, "PrimaryBrush");
            BarcodeValidationText.Text = validation.CheckDigit.HasValue
                ? $"Valid {_barcodeFormat.ToDisplayName()} • Check digit: {validation.CheckDigit} ({validation.NormalizedContent})"
                : $"Valid {_barcodeFormat.ToDisplayName()} ({validation.NormalizedContent.Length} chars)";

            try
            {
                var options = new BarcodeGenerationOptions(
                    Format: _barcodeFormat,
                    WidthPx: 800,
                    HeightPx: 320,
                    ShowHumanReadableText: ShowBarcodeNumbersCheck.IsChecked == true,
                    ForegroundColor: _fgColorHex,
                    BackgroundColor: _bgColorHex,
                    TransparentBackground: EffectiveTransparent);

                using var bitmap = await CodeGeneratorService.GenerateBarcodeBitmapAsync(raw, options);
                var frozen = CodeGeneratorService.ToFrozenBitmapSource(bitmap);
                SetPreview(frozen);
            }
            catch (Exception ex)
            {
                ClearPreview(ex.Message);
            }
        }
    }

    private void SetPreview(BitmapSource source)
    {
        _currentPreviewSource = source;
        PreviewImage.Source = source;
        PreviewPlaceholder.Visibility = Visibility.Collapsed;
        SaveButton.IsEnabled = true;
        CopyImageButton.IsEnabled = true;
    }

    private void ClearPreview(string message)
    {
        _currentPreviewSource = null;
        PreviewImage.Source = null;
        PreviewPlaceholder.Text = message;
        PreviewPlaceholder.Visibility = Visibility.Visible;
        SaveButton.IsEnabled = false;
        CopyImageButton.IsEnabled = false;
    }

    private async void OnSaveAsClick(object sender, RoutedEventArgs e)
    {
        var ext = _exportFormat switch
        {
            ExportFormat.Svg => "svg",
            ExportFormat.Jpeg => "jpg",
            _ => "png"
        };
        var filter = _exportFormat switch
        {
            ExportFormat.Svg => "SVG Vector (*.svg)|*.svg",
            ExportFormat.Jpeg => "JPEG Image (*.jpg)|*.jpg",
            _ => "PNG Image (*.png)|*.png"
        };

        var dialog = new SaveFileDialog
        {
            Title = "Save Generated Code",
            Filter = filter,
            DefaultExt = "." + ext,
            FileName = $"sanket_{(_isQrMode ? "qr" : _barcodeFormat.ToFormatKey().ToLowerInvariant())}_{DateTime.Now:yyyyMMdd_HHmmss}.{ext}"
        };

        if (dialog.ShowDialog() != true) return;

        SaveButton.IsEnabled = false;
        StatusText.Text = "Exporting...";

        try
        {
            if (_isQrMode)
            {
                var payload = BuildCurrentQrPayload();
                var opts = new QrGenerationOptions(
                    ErrorCorrection: _ecLevel,
                    QuietZoneMargin: (int)Math.Round(MarginSlider.Value),
                    SizePx: _exportSizePx,
                    ForegroundColor: _fgColorHex,
                    BackgroundColor: _bgColorHex,
                    TransparentBackground: EffectiveTransparent);

                await ExportService.SaveQrAsync(payload, opts, _exportFormat, dialog.FileName);

                if (_settingsManager.Current.SaveHistory)
                {
                    _historyRepository.Insert(new HistoryEntry
                    {
                        Mode = HistoryEntry.ModeQr,
                        Direction = HistoryEntry.DirectionGenerated,
                        Format = _selectedTemplate.ToString().ToUpperInvariant(),
                        RawContent = payload
                    });
                    HistoryUpdated?.Invoke(this, EventArgs.Empty);
                }
            }
            else
            {
                var raw = _barcodeFormat == BarcodeValidator.BarcodeType.Code39
                    ? BarcodeValueBox.Text.Trim().ToUpperInvariant()
                    : BarcodeValueBox.Text.Trim();
                var validation = BarcodeValidator.Validate(_barcodeFormat, raw);
                var height = Math.Clamp((int)Math.Round(_exportSizePx * 0.4), BarcodeGenerationOptions.MinHeightPx, BarcodeGenerationOptions.MaxHeightPx);

                var opts = new BarcodeGenerationOptions(
                    Format: _barcodeFormat,
                    WidthPx: _exportSizePx,
                    HeightPx: height,
                    ShowHumanReadableText: ShowBarcodeNumbersCheck.IsChecked == true,
                    ForegroundColor: _fgColorHex,
                    BackgroundColor: _bgColorHex,
                    TransparentBackground: EffectiveTransparent);

                await ExportService.SaveBarcodeAsync(raw, opts, _exportFormat, dialog.FileName);

                if (_settingsManager.Current.SaveHistory)
                {
                    _historyRepository.Insert(new HistoryEntry
                    {
                        Mode = HistoryEntry.ModeBarcode,
                        Direction = HistoryEntry.DirectionGenerated,
                        Format = _barcodeFormat.ToFormatKey(),
                        RawContent = validation.NormalizedContent
                    });
                    HistoryUpdated?.Invoke(this, EventArgs.Empty);
                }
            }

            _lastSavedFilePath = dialog.FileName;
            _settingsManager.Update(s => s.DefaultExportSizePx = _exportSizePx);
            StatusText.Text = $"Saved to {dialog.FileName}";
        }
        catch (Exception ex)
        {
            StatusText.Text = $"Export failed: {ex.Message}";
        }
        finally
        {
            SaveButton.IsEnabled = _currentPreviewSource is not null;
        }
    }

    private void OnCopyImageClick(object sender, RoutedEventArgs e)
    {
        if (_currentPreviewSource is null) return;
        Clipboard.SetImage(_currentPreviewSource);
        StatusText.Text = "Image copied to clipboard.";
    }

    private void OnOpenFolderClick(object sender, RoutedEventArgs e)
    {
        try
        {
            if (!string.IsNullOrWhiteSpace(_lastSavedFilePath) && File.Exists(_lastSavedFilePath))
            {
                Process.Start(new ProcessStartInfo("explorer.exe", $"/select,\"{_lastSavedFilePath}\"") { UseShellExecute = true });
            }
            else
            {
                var pictures = Environment.GetFolderPath(Environment.SpecialFolder.MyPictures);
                Process.Start(new ProcessStartInfo("explorer.exe", pictures) { UseShellExecute = true });
            }
        }
        catch (Exception ex)
        {
            StatusText.Text = $"Unable to open folder: {ex.Message}";
        }
    }

    private static int SnapResolution(int value) =>
        ResolutionSteps.MinBy(step => Math.Abs(step - value));
}
