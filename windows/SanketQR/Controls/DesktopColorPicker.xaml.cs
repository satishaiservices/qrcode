using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using SanketQR.Services;

namespace SanketQR.Controls;

/// <summary>
/// W3Schools-style interactive desktop Color Picker dialog with:
/// - 2D Saturation / Brightness square with click-and-drag crosshair
/// - Hue rainbow bar
/// - 9-step Lighter/Darker shades strip
/// - Live-synced Hex input, RGB/HSL readouts, and HTML/CSS named color selector
/// - Recent Colors persisted in settings.json
/// </summary>
public partial class DesktopColorPicker : Window
{
    private static readonly string[] NamedColorPresets =
    [
        "Black", "White", "SaddleBrown", "Navy", "Crimson", "DarkGreen",
        "SlateBlue", "Teal", "Indigo", "Purple", "DarkSlateGray", "Maroon",
        "ForestGreen", "SteelBlue", "Chocolate", "Coral", "Gold", "Gray",
        "DimGray", "Silver", "Firebrick", "MidnightBlue", "Olive", "Brown"
    ];

    private readonly SettingsManager _settingsManager;
    private double _hue;        // 0..360
    private double _saturation; // 0..1
    private double _value;      // 0..1
    private bool _isDraggingSv;
    private bool _isDraggingHue;
    private bool _suppressTextSync;

    public string SelectedHexColor { get; private set; }

    public DesktopColorPicker(string initialHex, SettingsManager settingsManager, string title = "Pick Color")
    {
        InitializeComponent();
        Title = title;
        _settingsManager = settingsManager;

        foreach (var name in NamedColorPresets)
        {
            ColorNameCombo.Items.Add(name);
        }

        var initial = ColorParser.ParseOrDefault(initialHex, System.Drawing.Color.Black);
        SelectedHexColor = ColorParser.ToHexRgb(initial);
        RgbToHsv(initial.R, initial.G, initial.B, out _hue, out _saturation, out _value);

        RenderRecentColors();
        UpdateAllUi();
    }

    private void UpdateAllUi(bool updateHexBox = true)
    {
        var (r, g, b) = HsvToRgb(_hue, _saturation, _value);
        var currentMediaColor = Color.FromRgb(r, g, b);
        var (hr, hg, hb) = HsvToRgb(_hue, 1.0, 1.0);
        var (h, s, l) = ColorParser.RgbToHsl(r, g, b);

        SelectedHexColor = $"#{r:X2}{g:X2}{b:X2}";
        ColorPreviewBox.Background = new SolidColorBrush(currentMediaColor);
        SvHueRect.Fill = new SolidColorBrush(Color.FromRgb(hr, hg, hb));
        ReadoutText.Text = $"{SelectedHexColor}  •  RGB({r}, {g}, {b})  •  HSL({Math.Round(h)}°, {Math.Round(s * 100)}%, {Math.Round(l * 100)}%)";

        // Position SV crosshair
        var svX = _saturation * SvCanvas.Width;
        var svY = (1.0 - _value) * SvCanvas.Height;
        Canvas.SetLeft(SvThumb, svX - SvThumb.Width / 2);
        Canvas.SetTop(SvThumb, svY - SvThumb.Height / 2);

        // Position Hue thumb
        var hueX = (_hue / 360.0) * HueCanvas.Width;
        Canvas.SetLeft(HueThumb, Math.Clamp(hueX - HueThumb.Width / 2, 0, HueCanvas.Width - HueThumb.Width));

        if (updateHexBox)
        {
            _suppressTextSync = true;
            HexTextBox.Text = SelectedHexColor;
            _suppressTextSync = false;
        }

        RenderShadesStrip(h, s);
    }

    private void RenderShadesStrip(double h, double s)
    {
        ShadesStrip.Children.Clear();
        double[] lightnessSteps = [0.92, 0.80, 0.68, 0.56, 0.45, 0.35, 0.26, 0.17, 0.09];
        foreach (var l in lightnessSteps)
        {
            var (r, g, b) = ColorParser.HslToRgb(h, s, l);
            var hex = $"#{r:X2}{g:X2}{b:X2}";
            var btn = new Button
            {
                Background = new SolidColorBrush(Color.FromRgb(r, g, b)),
                BorderThickness = new Thickness(0),
                Cursor = Cursors.Hand,
                ToolTip = hex,
                Tag = hex
            };
            btn.Click += (_, _) =>
            {
                RgbToHsv(r, g, b, out _hue, out _saturation, out _value);
                UpdateAllUi();
            };
            ShadesStrip.Children.Add(btn);
        }
    }

    private void RenderRecentColors()
    {
        RecentColorsPanel.Children.Clear();
        var recent = _settingsManager.Current.RecentColors;
        if (recent.Count == 0)
        {
            var emptyText = new TextBlock
            {
                Text = "No recent colors yet.",
                FontSize = 11.5
            };
            emptyText.SetResourceReference(TextBlock.ForegroundProperty, "OnSurfaceMutedBrush");
            RecentColorsPanel.Children.Add(emptyText);
            return;
        }

        foreach (var hex in recent.Take(10))
        {
            if (!ColorParser.TryParseColor(hex, out var parsed)) continue;
            var swatch = new Button
            {
                Width = 26,
                Height = 26,
                Margin = new Thickness(0, 0, 6, 4),
                Cursor = Cursors.Hand,
                ToolTip = hex,
                Background = new SolidColorBrush(Color.FromRgb(parsed.R, parsed.G, parsed.B)),
                BorderThickness = new Thickness(1)
            };
            swatch.SetResourceReference(BorderBrushProperty, "BorderBrushToken");
            swatch.Click += (_, _) =>
            {
                RgbToHsv(parsed.R, parsed.G, parsed.B, out _hue, out _saturation, out _value);
                UpdateAllUi();
            };
            RecentColorsPanel.Children.Add(swatch);
        }
    }

    private void OnSvMouseDown(object sender, MouseButtonEventArgs e)
    {
        _isDraggingSv = true;
        SvCanvas.CaptureMouse();
        ApplySvPosition(e.GetPosition(SvCanvas));
    }

    private void OnSvMouseMove(object sender, MouseEventArgs e)
    {
        if (_isDraggingSv)
        {
            ApplySvPosition(e.GetPosition(SvCanvas));
        }
    }

    private void OnSvMouseUp(object sender, MouseButtonEventArgs e)
    {
        _isDraggingSv = false;
        SvCanvas.ReleaseMouseCapture();
    }

    private void ApplySvPosition(Point p)
    {
        _saturation = Math.Clamp(p.X / SvCanvas.Width, 0.0, 1.0);
        _value = Math.Clamp(1.0 - (p.Y / SvCanvas.Height), 0.0, 1.0);
        UpdateAllUi();
    }

    private void OnHueMouseDown(object sender, MouseButtonEventArgs e)
    {
        _isDraggingHue = true;
        HueCanvas.CaptureMouse();
        ApplyHuePosition(e.GetPosition(HueCanvas));
    }

    private void OnHueMouseMove(object sender, MouseEventArgs e)
    {
        if (_isDraggingHue)
        {
            ApplyHuePosition(e.GetPosition(HueCanvas));
        }
    }

    private void OnHueMouseUp(object sender, MouseButtonEventArgs e)
    {
        _isDraggingHue = false;
        HueCanvas.ReleaseMouseCapture();
    }

    private void ApplyHuePosition(Point p)
    {
        _hue = Math.Clamp(p.X / HueCanvas.Width, 0.0, 1.0) * 359.9;
        UpdateAllUi();
    }

    private void OnHexTextChanged(object sender, TextChangedEventArgs e)
    {
        if (_suppressTextSync) return;
        if (ColorParser.TryParseColor(HexTextBox.Text, out var parsed) && parsed.A == 255)
        {
            RgbToHsv(parsed.R, parsed.G, parsed.B, out _hue, out _saturation, out _value);
            UpdateAllUi(updateHexBox: false);
        }
    }

    private void OnColorNameSelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (ColorNameCombo.SelectedItem is string name)
        {
            ApplyColorName(name);
        }
    }

    private void OnColorNameCommitted(object sender, RoutedEventArgs e) => ApplyColorName(ColorNameCombo.Text);

    private void OnColorNameKeyDown(object sender, KeyEventArgs e)
    {
        if (e.Key == Key.Enter)
        {
            ApplyColorName(ColorNameCombo.Text);
        }
    }

    private void ApplyColorName(string? name)
    {
        if (string.IsNullOrWhiteSpace(name)) return;
        if (ColorParser.TryParseColor(name, out var parsed) && parsed.A > 0)
        {
            RgbToHsv(parsed.R, parsed.G, parsed.B, out _hue, out _saturation, out _value);
            UpdateAllUi();
        }
    }

    private void OnApplyClick(object sender, RoutedEventArgs e)
    {
        _settingsManager.AddRecentColor(SelectedHexColor);
        DialogResult = true;
        Close();
    }

    private void OnCancelClick(object sender, RoutedEventArgs e)
    {
        DialogResult = false;
        Close();
    }

    private static (byte R, byte G, byte B) HsvToRgb(double h, double s, double v)
    {
        var c = v * s;
        var x = c * (1 - Math.Abs((h / 60.0) % 2 - 1));
        var m = v - c;
        double r1 = 0, g1 = 0, b1 = 0;

        if (h < 60) { r1 = c; g1 = x; }
        else if (h < 120) { r1 = x; g1 = c; }
        else if (h < 180) { g1 = c; b1 = x; }
        else if (h < 240) { g1 = x; b1 = c; }
        else if (h < 300) { r1 = x; b1 = c; }
        else { r1 = c; b1 = x; }

        return (
            (byte)Math.Round((r1 + m) * 255),
            (byte)Math.Round((g1 + m) * 255),
            (byte)Math.Round((b1 + m) * 255));
    }

    private static void RgbToHsv(byte r, byte g, byte b, out double h, out double s, out double v)
    {
        double rd = r / 255.0, gd = g / 255.0, bd = b / 255.0;
        var max = Math.Max(rd, Math.Max(gd, bd));
        var min = Math.Min(rd, Math.Min(gd, bd));
        var delta = max - min;

        h = 0;
        if (delta > 0.0001)
        {
            if (Math.Abs(max - rd) < 0.0001) h = 60 * (((gd - bd) / delta) % 6);
            else if (Math.Abs(max - gd) < 0.0001) h = 60 * (((bd - rd) / delta) + 2);
            else h = 60 * (((rd - gd) / delta) + 4);
            if (h < 0) h += 360;
        }

        s = max <= 0.0001 ? 0 : delta / max;
        v = max;
    }
}
