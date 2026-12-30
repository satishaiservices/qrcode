using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using FlashCap;
using Microsoft.Win32;
using SanketQR.Models;
using SanketQR.Services;

namespace SanketQR.Views;

public partial class ScanView : UserControl
{
    private readonly SettingsManager _settingsManager;
    private readonly HistoryRepository _historyRepository;

    private ScanFilter _activeFilter = ScanFilter.QrOnly;
    private ScanDecodedResult? _currentResult;
    private CaptureDevice? _captureDevice;
    private bool _isCameraRunning;
    private int _isDecodingFrame;
    private long _lastDecodeTickMs;
    private readonly Stopwatch _frameClock = Stopwatch.StartNew();

    public event EventHandler? HistoryUpdated;

    public ScanView(SettingsManager settingsManager, HistoryRepository historyRepository)
    {
        _settingsManager = settingsManager;
        _historyRepository = historyRepository;
        InitializeComponent();
    }

    /// <summary>Public paste handler also invoked by MainWindow on Ctrl+V.</summary>
    public async Task PasteFromClipboardAsync()
    {
        if (!Clipboard.ContainsImage())
        {
            ScanFeedbackText.Text = "Clipboard does not contain an image.";
            return;
        }

        var image = Clipboard.GetImage();
        if (image is null)
        {
            ScanFeedbackText.Text = "Unable to read image from clipboard.";
            return;
        }

        ScanFeedbackText.Text = "Decoding clipboard image...";
        try
        {
            var decoded = await CodeScannerService.DecodeBitmapSourceAsync(image, ScanFilter.All);
            if (decoded is null)
            {
                ScanFeedbackText.Text = "No QR code or supported barcode found in clipboard image.";
                return;
            }
            DisplayResult(decoded, autoSaveToHistory: false);
        }
        catch (Exception ex)
        {
            ScanFeedbackText.Text = $"Decode error: {ex.Message}";
        }
    }

    /// <summary>Immediately stops and disposes the webcam (called on tab switch or window close).</summary>
    public async void StopCamera()
    {
        if (!_isCameraRunning && _captureDevice is null)
        {
            return;
        }

        _isCameraRunning = false;
        var device = _captureDevice;
        _captureDevice = null;

        CameraToggleButton.Content = "Start Camera";
        CameraStatusText.Text = "Camera is off (privacy & low power).";
        CameraPreviewImage.Source = null;
        CameraPlaceholder.Visibility = Visibility.Visible;

        if (device is not null)
        {
            try
            {
                await device.StopAsync();
            }
            catch
            {
                // Ignore device disconnect race during shutdown.
            }
            finally
            {
                device.Dispose();
            }
        }
    }

    private void OnScanModeChanged(object sender, RoutedEventArgs e)
    {
        _activeFilter = ScanQrRadio.IsChecked == true ? ScanFilter.QrOnly : ScanFilter.BarcodeOnly;
    }

    private void OnDragOver(object sender, DragEventArgs e)
    {
        if (e.Data.GetDataPresent(DataFormats.FileDrop))
        {
            e.Effects = DragDropEffects.Copy;
            DropZoneBorder.BorderBrush = (System.Windows.Media.Brush)FindResource("PrimaryBrush");
            DropZoneBorder.BorderThickness = new Thickness(2);
        }
        else
        {
            e.Effects = DragDropEffects.None;
        }
        e.Handled = true;
    }

    private void OnDragLeave(object sender, DragEventArgs e)
    {
        DropZoneBorder.BorderBrush = (System.Windows.Media.Brush)FindResource("BorderBrushToken");
        DropZoneBorder.BorderThickness = new Thickness(1);
    }

    private async void OnDrop(object sender, DragEventArgs e)
    {
        DropZoneBorder.BorderBrush = (System.Windows.Media.Brush)FindResource("BorderBrushToken");
        DropZoneBorder.BorderThickness = new Thickness(1);

        if (e.Data.GetData(DataFormats.FileDrop) is not string[] files || files.Length == 0)
        {
            return;
        }

        await DecodeFilePathAsync(files[0]);
    }

    private async void OnBrowseImageClick(object sender, RoutedEventArgs e)
    {
        var dialog = new OpenFileDialog
        {
            Title = "Select QR Code or Barcode Image",
            Filter = "Image Files (*.png;*.jpg;*.jpeg;*.bmp;*.gif)|*.png;*.jpg;*.jpeg;*.bmp;*.gif|All Files (*.*)|*.*"
        };

        if (dialog.ShowDialog() == true)
        {
            await DecodeFilePathAsync(dialog.FileName);
        }
    }

    private async void OnPasteClipboardClick(object sender, RoutedEventArgs e) =>
        await PasteFromClipboardAsync();

    private async Task DecodeFilePathAsync(string path)
    {
        ScanFeedbackText.Text = "Decoding image...";
        try
        {
            var decoded = await CodeScannerService.DecodeFileAsync(path, ScanFilter.All);
            if (decoded is null)
            {
                ScanFeedbackText.Text = "No QR code or supported barcode found in that image.";
                return;
            }
            DisplayResult(decoded, autoSaveToHistory: false);
        }
        catch (Exception ex)
        {
            ScanFeedbackText.Text = $"Unable to decode image: {ex.Message}";
        }
    }

    private async void OnToggleCameraClick(object sender, RoutedEventArgs e)
    {
        if (_isCameraRunning)
        {
            StopCamera();
            return;
        }

        CameraToggleButton.IsEnabled = false;
        CameraStatusText.Text = "Starting webcam...";

        try
        {
            var devices = new CaptureDevices();
            var descriptor = devices.EnumerateDescriptors()
                .FirstOrDefault(d => d.Characteristics.Length > 0);

            if (descriptor is null)
            {
                CameraStatusText.Text = "No webcam detected on this PC.";
                return;
            }

            var characteristic = descriptor.Characteristics
                .OrderBy(c => Math.Abs(c.Width - 640) + Math.Abs(c.Height - 480))
                .First();

            var device = await descriptor.OpenAsync(characteristic, OnPixelBufferArrived);
            _captureDevice = device;
            _isCameraRunning = true;
            await device.StartAsync();

            CameraToggleButton.Content = "Stop Camera";
            CameraStatusText.Text = $"Live: {descriptor.Name} ({characteristic.Width}×{characteristic.Height})";
            CameraPlaceholder.Visibility = Visibility.Collapsed;
        }
        catch (Exception ex)
        {
            CameraStatusText.Text = $"Camera error: {ex.Message}";
            StopCamera();
        }
        finally
        {
            CameraToggleButton.IsEnabled = true;
        }
    }

    private void OnPixelBufferArrived(PixelBufferScope bufferScope)
    {
        if (!_isCameraRunning)
        {
            bufferScope.ReleaseNow();
            return;
        }

        byte[] imageBytes;
        try
        {
            imageBytes = bufferScope.Buffer.ExtractImage();
        }
        catch
        {
            bufferScope.ReleaseNow();
            return;
        }
        finally
        {
            bufferScope.ReleaseNow();
        }

        if (imageBytes.Length == 0) return;

        // Render live preview frame smoothly
        Dispatcher.BeginInvoke(() =>
        {
            if (!_isCameraRunning) return;
            try
            {
                using var ms = new MemoryStream(imageBytes);
                var bi = new BitmapImage();
                bi.BeginInit();
                bi.CacheOption = BitmapCacheOption.OnLoad;
                bi.StreamSource = ms;
                bi.EndInit();
                bi.Freeze();
                CameraPreviewImage.Source = bi;
            }
            catch
            {
                // Ignore transient corrupt frame.
            }
        });

        // Throttle ZXing decoding to ~150 ms cooldown (~6.6 FPS)
        var now = _frameClock.ElapsedMilliseconds;
        if (now - _lastDecodeTickMs < 150) return;
        if (Interlocked.CompareExchange(ref _isDecodingFrame, 1, 0) != 0) return;
        _lastDecodeTickMs = now;

        _ = Task.Run(() =>
        {
            try
            {
                using var ms = new MemoryStream(imageBytes);
                using var bmp = new Bitmap(ms);
                var decoded = CodeScannerService.DecodeBitmap(bmp, _activeFilter);
                if (decoded is not null)
                {
                    Dispatcher.BeginInvoke(() =>
                    {
                        if (!_isCameraRunning) return;
                        StopCamera();
                        DisplayResult(decoded, autoSaveToHistory: _settingsManager.Current.SaveHistory);
                    });
                }
            }
            catch
            {
                // Ignore decode failure on single frame.
            }
            finally
            {
                Interlocked.Exchange(ref _isDecodingFrame, 0);
            }
        });
    }

    private void DisplayResult(ScanDecodedResult decoded, bool autoSaveToHistory)
    {
        _currentResult = decoded;
        var payload = decoded.Payload;

        TypeBadgeText.Text = payload.Format.Replace('_', '-');
        TypeBadgeBorder.Visibility = Visibility.Visible;
        ResultTitleText.Text = payload.DisplayTitle;
        DecodedContentBox.Text = SecuritySanitizer.SanitizeDisplayText(decoded.RawText);

        CopyResultButton.IsEnabled = true;
        SaveHistoryButton.IsEnabled = true;

        if (payload is ParsedPayload.Url url && url.HasWarning)
        {
            WarningBannerText.Text = url.WarningMessage ?? "Review this URL carefully before opening.";
            WarningBanner.Visibility = Visibility.Visible;
        }
        else
        {
            WarningBanner.Visibility = Visibility.Collapsed;
        }

        // Configure primary confirmed action (NEVER auto-launches URLs)
        switch (payload)
        {
            case ParsedPayload.Url urlPayload:
                OpenActionButton.Content = urlPayload.IsAllowedForLaunch ? "Open Link" : "Blocked Link";
                OpenActionButton.IsEnabled = urlPayload.IsAllowedForLaunch;
                break;
            case ParsedPayload.Email:
                OpenActionButton.Content = "Send Email";
                OpenActionButton.IsEnabled = true;
                break;
            case ParsedPayload.Sms:
                OpenActionButton.Content = "Send SMS";
                OpenActionButton.IsEnabled = true;
                break;
            case ParsedPayload.Phone:
                OpenActionButton.Content = "Call Number";
                OpenActionButton.IsEnabled = true;
                break;
            case ParsedPayload.Upi:
                OpenActionButton.Content = "Open UPI";
                OpenActionButton.IsEnabled = true;
                break;
            default:
                OpenActionButton.Content = "Open Link";
                OpenActionButton.IsEnabled = false;
                break;
        }

        if (_settingsManager.Current.AutoCopyOnScan)
        {
            Clipboard.SetText(decoded.RawText);
            ScanFeedbackText.Text = "Decoded and copied to clipboard (preview shown first).";
        }
        else
        {
            ScanFeedbackText.Text = "Decoded offline. Review the full content before taking action.";
        }

        if (autoSaveToHistory)
        {
            SaveCurrentToHistory();
        }
    }

    private void OnOpenActionClick(object sender, RoutedEventArgs e)
    {
        if (_currentResult is null) return;

        var ok = _currentResult.Payload switch
        {
            ParsedPayload.Url url => SecuritySanitizer.TryLaunchConfirmedUrl(url.NormalizedUrl, out _),
            _ => SecuritySanitizer.TryLaunchConfirmedUri(_currentResult.RawText, out _)
        };

        ScanFeedbackText.Text = ok
            ? "Opened external handler."
            : "Blocked unsafe URI or no app available to open this link.";
    }

    private void OnCopyResultClick(object sender, RoutedEventArgs e)
    {
        if (_currentResult is null) return;
        Clipboard.SetText(_currentResult.RawText);
        ScanFeedbackText.Text = "Copied decoded content to clipboard.";
    }

    private void OnSaveToHistoryClick(object sender, RoutedEventArgs e)
    {
        if (_currentResult is null) return;
        SaveCurrentToHistory();
    }

    private void SaveCurrentToHistory()
    {
        if (_currentResult is null) return;
        _historyRepository.Insert(new HistoryEntry
        {
            Mode = _currentResult.Payload.Mode,
            Direction = HistoryEntry.DirectionScanned,
            Format = _currentResult.FormatKey,
            RawContent = _currentResult.RawText
        });
        HistoryUpdated?.Invoke(this, EventArgs.Empty);
        ScanFeedbackText.Text = "Saved to local SQLite history.";
    }
}
