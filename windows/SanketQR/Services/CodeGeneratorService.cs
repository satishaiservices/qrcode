using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.Drawing.Text;
using System.Globalization;
using System.Runtime.InteropServices;
using System.Windows.Media.Imaging;
using ZXing;
using ZXing.Common;
using ZXing.QrCode;
using ZXing.QrCode.Internal;

namespace SanketQR.Services;

public enum QrEcLevel
{
    L,
    M,
    Q,
    H
}

public sealed record QrGenerationOptions(
    QrEcLevel ErrorCorrection = QrEcLevel.M,
    int QuietZoneMargin = 4,
    int SizePx = 512,
    string ForegroundColor = "#000000",
    string BackgroundColor = "#FFFFFF",
    bool TransparentBackground = false)
{
    public const int MinSizePx = 256;
    public const int MaxSizePx = 4096;
    public int ClampedSizePx => Math.Clamp(SizePx, MinSizePx, MaxSizePx);
    public int ClampedMargin => Math.Clamp(QuietZoneMargin, 0, 16);
}

public sealed record BarcodeGenerationOptions(
    BarcodeValidator.BarcodeType Format = BarcodeValidator.BarcodeType.Ean13,
    int WidthPx = 800,
    int HeightPx = 320,
    float QuietZoneFraction = 0.06f,
    bool ShowHumanReadableText = true,
    string ForegroundColor = "#000000",
    string BackgroundColor = "#FFFFFF",
    bool TransparentBackground = false)
{
    public const int MinWidthPx = 256;
    public const int MaxWidthPx = 4096;
    public const int MinHeightPx = 120;
    public const int MaxHeightPx = 2048;

    public int ClampedWidthPx => Math.Clamp(WidthPx, MinWidthPx, MaxWidthPx);
    public int ClampedHeightPx => Math.Clamp(HeightPx, MinHeightPx, MaxHeightPx);
    public float ClampedQuietZoneFraction => Math.Clamp(QuietZoneFraction, 0f, 0.2f);
}

public sealed record EncodedBarcodeData(
    BitMatrix Matrix,
    BarcodeValidator.BarcodeType Format,
    string NormalizedContent,
    string HumanReadableLabel);

/// <summary>
/// Parses hex (#RGB, #RRGGBB, #AARRGGBB) and named HTML/CSS color strings (including "transparent").
/// </summary>
public static class ColorParser
{
    public static bool TryParseColor(string? input, out Color color)
    {
        color = Color.Black;
        if (string.IsNullOrWhiteSpace(input))
        {
            return false;
        }

        var trimmed = input.Trim();
        if (trimmed.Equals("transparent", StringComparison.OrdinalIgnoreCase))
        {
            color = Color.Transparent;
            return true;
        }

        if (trimmed.StartsWith('#'))
        {
            var hex = trimmed[1..];
            if (hex.Length == 3 &&
                int.TryParse($"{hex[0]}{hex[0]}{hex[1]}{hex[1]}{hex[2]}{hex[2]}", NumberStyles.HexNumber, CultureInfo.InvariantCulture, out var rgb3))
            {
                color = Color.FromArgb(255, (rgb3 >> 16) & 0xFF, (rgb3 >> 8) & 0xFF, rgb3 & 0xFF);
                return true;
            }
            if (hex.Length == 6 &&
                int.TryParse(hex, NumberStyles.HexNumber, CultureInfo.InvariantCulture, out var rgb6))
            {
                color = Color.FromArgb(255, (rgb6 >> 16) & 0xFF, (rgb6 >> 8) & 0xFF, rgb6 & 0xFF);
                return true;
            }
            if (hex.Length == 8 &&
                uint.TryParse(hex, NumberStyles.HexNumber, CultureInfo.InvariantCulture, out var argb8))
            {
                color = Color.FromArgb(
                    (int)((argb8 >> 24) & 0xFF),
                    (int)((argb8 >> 16) & 0xFF),
                    (int)((argb8 >> 8) & 0xFF),
                    (int)(argb8 & 0xFF));
                return true;
            }

            return false;
        }

        // Named HTML/CSS colors (e.g., "navy", "saddlebrown", "crimson", "white")
        var named = Color.FromName(trimmed);
        if (named.IsKnownColor || named.IsNamedColor)
        {
            // FromName returns A=0, R=0, G=0, B=0 with IsKnownColor=false for unrecognized names.
            if (named.IsKnownColor)
            {
                color = named;
                return true;
            }
        }

        // Also allow bare 6-digit hex without '#'
        if (trimmed.Length == 6 &&
            int.TryParse(trimmed, NumberStyles.HexNumber, CultureInfo.InvariantCulture, out var bareRgb))
        {
            color = Color.FromArgb(255, (bareRgb >> 16) & 0xFF, (bareRgb >> 8) & 0xFF, bareRgb & 0xFF);
            return true;
        }

        return false;
    }

    public static Color ParseOrDefault(string? input, Color fallback) =>
        TryParseColor(input, out var color) ? color : fallback;

    public static string ToHexRgb(Color color) =>
        $"#{color.R:X2}{color.G:X2}{color.B:X2}";

    public static (double H, double S, double L) RgbToHsl(byte r, byte g, byte b)
    {
        double rd = r / 255.0, gd = g / 255.0, bd = b / 255.0;
        var max = Math.Max(rd, Math.Max(gd, bd));
        var min = Math.Min(rd, Math.Min(gd, bd));
        var delta = max - min;
        var l = (max + min) / 2.0;

        double h = 0, s = 0;
        if (delta > 0.0001)
        {
            s = l > 0.5 ? delta / (2.0 - max - min) : delta / (max + min);
            if (Math.Abs(max - rd) < 0.0001) h = 60 * (((gd - bd) / delta) % 6);
            else if (Math.Abs(max - gd) < 0.0001) h = 60 * (((bd - rd) / delta) + 2);
            else h = 60 * (((rd - gd) / delta) + 4);
            if (h < 0) h += 360;
        }

        return (h, s, l);
    }

    public static (byte R, byte G, byte B) HslToRgb(double h, double s, double l)
    {
        var c = (1 - Math.Abs(2 * l - 1)) * s;
        var x = c * (1 - Math.Abs((h / 60.0) % 2 - 1));
        var m = l - c / 2;
        double r1 = 0, g1 = 0, b1 = 0;

        if (h < 60) { r1 = c; g1 = x; }
        else if (h < 120) { r1 = x; g1 = c; }
        else if (h < 180) { g1 = c; b1 = x; }
        else if (h < 240) { g1 = x; b1 = c; }
        else if (h < 300) { r1 = x; b1 = c; }
        else { r1 = c; b1 = x; }

        return (
            (byte)Math.Round(Math.Clamp(r1 + m, 0, 1) * 255),
            (byte)Math.Round(Math.Clamp(g1 + m, 0, 1) * 255),
            (byte)Math.Round(Math.Clamp(b1 + m, 0, 1) * 255));
    }
}

/// <summary>
/// High-performance offline QR & 1D Barcode generator running strictly on background threads (Task.Run).
/// Pure QR codes only (no center logo). Uses a single-row LockBits buffer for memory safety up to 4096 px.
/// </summary>
public static class CodeGeneratorService
{
    public static BitMatrix EncodeQrMatrix(string content, QrEcLevel ecLevel = QrEcLevel.M)
    {
        if (string.IsNullOrEmpty(content))
        {
            throw new ArgumentException("QR content cannot be empty.", nameof(content));
        }

        var zxingEc = ecLevel switch
        {
            QrEcLevel.L => ErrorCorrectionLevel.L,
            QrEcLevel.Q => ErrorCorrectionLevel.Q,
            QrEcLevel.H => ErrorCorrectionLevel.H,
            _ => ErrorCorrectionLevel.M
        };

        var hints = new Dictionary<EncodeHintType, object>
        {
            [EncodeHintType.ERROR_CORRECTION] = zxingEc,
            [EncodeHintType.CHARACTER_SET] = "UTF-8",
            [EncodeHintType.MARGIN] = 0
        };

        return new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints);
    }

    public static EncodedBarcodeData EncodeBarcodeMatrix(string content, BarcodeValidator.BarcodeType format)
    {
        var validation = BarcodeValidator.Validate(format, content);
        if (!validation.IsValid)
        {
            throw new ArgumentException(validation.ErrorMessage ?? $"Invalid {format.ToDisplayName()} input.", nameof(content));
        }

        var zxingFormat = format switch
        {
            BarcodeValidator.BarcodeType.Ean13 => BarcodeFormat.EAN_13,
            BarcodeValidator.BarcodeType.UpcA => BarcodeFormat.UPC_A,
            BarcodeValidator.BarcodeType.Ean8 => BarcodeFormat.EAN_8,
            BarcodeValidator.BarcodeType.Code128 => BarcodeFormat.CODE_128,
            BarcodeValidator.BarcodeType.Code39 => BarcodeFormat.CODE_39,
            BarcodeValidator.BarcodeType.Itf => BarcodeFormat.ITF,
            _ => throw new ArgumentOutOfRangeException(nameof(format))
        };

        var hints = new Dictionary<EncodeHintType, object>
        {
            [EncodeHintType.MARGIN] = 0
        };

        var matrix = new MultiFormatWriter().encode(validation.NormalizedContent, zxingFormat, 0, 1, hints);
        return new EncodedBarcodeData(matrix, format, validation.NormalizedContent, FormatRetailLabel(format, validation.NormalizedContent));
    }

    public static string FormatRetailLabel(BarcodeValidator.BarcodeType format, string normalized) => format switch
    {
        BarcodeValidator.BarcodeType.Ean13 when normalized.Length == 13 =>
            $"{normalized[0]}  {normalized[1..7]}  {normalized[7..13]}",
        BarcodeValidator.BarcodeType.UpcA when normalized.Length == 12 =>
            $"{normalized[0]}  {normalized[1..6]}  {normalized[6..11]}  {normalized[11]}",
        BarcodeValidator.BarcodeType.Ean8 when normalized.Length == 8 =>
            $"{normalized[0..4]}  {normalized[4..8]}",
        _ => normalized
    };

    public static Task<Bitmap> GenerateQrBitmapAsync(string content, QrGenerationOptions options) =>
        Task.Run(() =>
        {
            var matrix = EncodeQrMatrix(content, options.ErrorCorrection);
            return RenderQrBitmap(matrix, options);
        });

    public static Task<Bitmap> GenerateBarcodeBitmapAsync(string content, BarcodeGenerationOptions options) =>
        Task.Run(() =>
        {
            var encoded = EncodeBarcodeMatrix(content, options.Format);
            return RenderBarcodeBitmap(encoded, options);
        });

    public static Bitmap RenderQrBitmap(BitMatrix matrix, QrGenerationOptions options)
    {
        var size = options.ClampedSizePx;
        var margin = options.ClampedMargin;
        var fg = ColorParser.ParseOrDefault(options.ForegroundColor, Color.Black);
        var bg = options.TransparentBackground
            ? Color.Transparent
            : ColorParser.ParseOrDefault(options.BackgroundColor, Color.White);
        var fgArgb = fg.ToArgb();
        var bgArgb = bg.ToArgb();
        var totalModules = matrix.Width + (margin * 2);

        Bitmap? bitmap = null;
        try
        {
            bitmap = new Bitmap(size, size, PixelFormat.Format32bppArgb);
            var rect = new Rectangle(0, 0, size, size);
            var data = bitmap.LockBits(rect, ImageLockMode.WriteOnly, PixelFormat.Format32bppArgb);
            try
            {
                // Single-row buffer avoids allocating a second 64 MB array at 4096 x 4096 px.
                var row = new int[size];

                if (totalModules <= size)
                {
                    var scale = size / totalModules;
                    var contentPx = totalModules * scale;
                    var offset = (size - contentPx) / 2;

                    Array.Fill(row, bgArgb);
                    for (var y = 0; y < offset; y++)
                    {
                        Marshal.Copy(row, 0, IntPtr.Add(data.Scan0, y * data.Stride), size);
                    }
                    for (var y = offset + contentPx; y < size; y++)
                    {
                        Marshal.Copy(row, 0, IntPtr.Add(data.Scan0, y * data.Stride), size);
                    }

                    for (var modY = 0; modY < totalModules; modY++)
                    {
                        Array.Fill(row, bgArgb);
                        var matrixY = modY - margin;
                        if (matrixY >= 0 && matrixY < matrix.Height)
                        {
                            for (var modX = 0; modX < matrix.Width; modX++)
                            {
                                if (matrix[modX, matrixY])
                                {
                                    var startX = offset + (modX + margin) * scale;
                                    Array.Fill(row, fgArgb, startX, scale);
                                }
                            }
                        }

                        var baseY = offset + modY * scale;
                        for (var dy = 0; dy < scale; dy++)
                        {
                            Marshal.Copy(row, 0, IntPtr.Add(data.Scan0, (baseY + dy) * data.Stride), size);
                        }
                    }
                }
                else
                {
                    for (var y = 0; y < size; y++)
                    {
                        Array.Fill(row, bgArgb);
                        var modY = (y * totalModules) / size - margin;
                        if (modY >= 0 && modY < matrix.Height)
                        {
                            for (var x = 0; x < size; x++)
                            {
                                var modX = (x * totalModules) / size - margin;
                                if (modX >= 0 && modX < matrix.Width && matrix[modX, modY])
                                {
                                    row[x] = fgArgb;
                                }
                            }
                        }
                        Marshal.Copy(row, 0, IntPtr.Add(data.Scan0, y * data.Stride), size);
                    }
                }
            }
            finally
            {
                bitmap.UnlockBits(data);
            }

            return bitmap;
        }
        catch (OutOfMemoryException ex)
        {
            bitmap?.Dispose();
            throw new InvalidOperationException($"Not enough memory to render {size}×{size} px QR code. Try a smaller resolution.", ex);
        }
    }

    public static Bitmap RenderBarcodeBitmap(EncodedBarcodeData encoded, BarcodeGenerationOptions options)
    {
        var width = options.ClampedWidthPx;
        var height = options.ClampedHeightPx;
        var fg = ColorParser.ParseOrDefault(options.ForegroundColor, Color.Black);
        var bg = options.TransparentBackground
            ? Color.Transparent
            : ColorParser.ParseOrDefault(options.BackgroundColor, Color.White);

        Bitmap? bitmap = null;
        try
        {
            bitmap = new Bitmap(width, height, PixelFormat.Format32bppArgb);
            using var graphics = Graphics.FromImage(bitmap);
            graphics.Clear(options.TransparentBackground ? Color.Transparent : bg);
            graphics.SmoothingMode = SmoothingMode.None;
            graphics.PixelOffsetMode = PixelOffsetMode.Half;

            var sidePadding = width * options.ClampedQuietZoneFraction;
            var topPadding = height * 0.08f;
            var bottomPadding = height * 0.06f;
            var drawableWidth = Math.Max(1f, width - sidePadding * 2f);
            var moduleWidth = drawableWidth / encoded.Matrix.Width;

            var textAreaHeight = options.ShowHumanReadableText ? Math.Max(24f, height * 0.22f) : 0f;
            var barHeight = Math.Max(16f, height - topPadding - bottomPadding - textAreaHeight);

            using (var barBrush = new SolidBrush(fg))
            {
                var x = 0;
                while (x < encoded.Matrix.Width)
                {
                    if (encoded.Matrix[x, 0])
                    {
                        var start = x;
                        while (x < encoded.Matrix.Width && encoded.Matrix[x, 0])
                        {
                            x++;
                        }
                        var left = sidePadding + start * moduleWidth;
                        var runWidth = (x - start) * moduleWidth;
                        graphics.FillRectangle(barBrush, left, topPadding, runWidth, barHeight);
                    }
                    else
                    {
                        x++;
                    }
                }
            }

            if (options.ShowHumanReadableText)
            {
                graphics.SmoothingMode = SmoothingMode.AntiAlias;
                graphics.TextRenderingHint = TextRenderingHint.AntiAliasGridFit;

                var label = encoded.HumanReadableLabel;
                var maxTextWidth = Math.Max(width * 0.7f, width - sidePadding * 1.2f);
                var fontSize = Math.Clamp(textAreaHeight * 0.62f, 10f, width / 14f);

                using var textBrush = new SolidBrush(fg);
                using var sf = new StringFormat
                {
                    Alignment = StringAlignment.Center,
                    LineAlignment = StringAlignment.Center
                };

                var font = new Font(FontFamily.GenericMonospace, fontSize, FontStyle.Regular, GraphicsUnit.Pixel);
                try
                {
                    var measured = graphics.MeasureString(label, font).Width;
                    if (measured > maxTextWidth && measured > 0f)
                    {
                        font.Dispose();
                        fontSize = Math.Max(9f, fontSize * (maxTextWidth / measured));
                        font = new Font(FontFamily.GenericMonospace, fontSize, FontStyle.Regular, GraphicsUnit.Pixel);
                    }

                    var textRect = new RectangleF(0, topPadding + barHeight, width, textAreaHeight);
                    graphics.DrawString(label, font, textBrush, textRect, sf);
                }
                finally
                {
                    font.Dispose();
                }
            }

            return bitmap;
        }
        catch (OutOfMemoryException ex)
        {
            bitmap?.Dispose();
            throw new InvalidOperationException($"Not enough memory to render {width}×{height} px barcode. Try a smaller resolution.", ex);
        }
    }

    /// <summary>Converts a GDI+ Bitmap to a frozen WPF BitmapSource safe for UI binding.</summary>
    public static BitmapSource ToFrozenBitmapSource(Bitmap bitmap)
    {
        using var stream = new System.IO.MemoryStream();
        bitmap.Save(stream, ImageFormat.Png);
        stream.Position = 0;

        var image = new BitmapImage();
        image.BeginInit();
        image.CacheOption = BitmapCacheOption.OnLoad;
        image.StreamSource = stream;
        image.EndInit();
        image.Freeze();
        return image;
    }
}
