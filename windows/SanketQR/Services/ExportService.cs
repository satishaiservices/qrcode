using System.Drawing;
using System.Drawing.Imaging;
using System.Globalization;
using System.IO;
using System.Text;
using ZXing.Common;

namespace SanketQR.Services;

public enum ExportFormat
{
    Png,
    Svg,
    Jpeg
}

/// <summary>
/// Exports QR codes and 1D barcodes offline in PNG (default, transparent alpha support),
/// SVG (vector XML with optional transparent background &amp; book-style &lt;text&gt;), and JPEG (solid).
/// </summary>
public static class ExportService
{
    private const long JpegQuality = 92L;

    public static string BuildQrSvg(BitMatrix matrix, QrGenerationOptions options)
    {
        var margin = options.ClampedMargin;
        var sizePx = options.ClampedSizePx;
        var totalModules = matrix.Width + (margin * 2);
        var fgHex = ColorParser.ToHexRgb(ColorParser.ParseOrDefault(options.ForegroundColor, Color.Black));

        var pathData = new StringBuilder(matrix.Width * matrix.Height);
        for (var y = 0; y < matrix.Height; y++)
        {
            var x = 0;
            while (x < matrix.Width)
            {
                if (matrix[x, y])
                {
                    var start = x;
                    while (x < matrix.Width && matrix[x, y]) x++;
                    var run = x - start;
                    pathData.Append('M')
                            .Append(start + margin)
                            .Append(',')
                            .Append(y + margin)
                            .Append('h')
                            .Append(run)
                            .Append("v1h-")
                            .Append(run)
                            .Append('z');
                }
                else
                {
                    x++;
                }
            }
        }

        var sb = new StringBuilder();
        sb.AppendLine("""<?xml version="1.0" encoding="UTF-8"?>""");
        sb.AppendLine($"""<svg xmlns="http://www.w3.org/2000/svg" version="1.1" width="{sizePx}" height="{sizePx}" viewBox="0 0 {totalModules} {totalModules}" shape-rendering="crispEdges">""");
        if (!options.TransparentBackground)
        {
            var bgHex = ColorParser.ToHexRgb(ColorParser.ParseOrDefault(options.BackgroundColor, Color.White));
            sb.AppendLine($"""  <rect width="{totalModules}" height="{totalModules}" fill="{bgHex}"/>""");
        }
        if (pathData.Length > 0)
        {
            sb.AppendLine($"""  <path fill="{fgHex}" d="{pathData}"/>""");
        }
        sb.Append("</svg>");
        return sb.ToString();
    }

    public static string BuildBarcodeSvg(EncodedBarcodeData encoded, BarcodeGenerationOptions options)
    {
        var width = options.ClampedWidthPx;
        var height = options.ClampedHeightPx;
        var moduleCount = encoded.Matrix.Width;
        var fgHex = ColorParser.ToHexRgb(ColorParser.ParseOrDefault(options.ForegroundColor, Color.Black));

        var sidePadding = width * options.ClampedQuietZoneFraction;
        var topPadding = height * 0.08f;
        var bottomPadding = height * 0.06f;
        var drawableWidth = Math.Max(1f, width - sidePadding * 2f);
        var moduleWidth = drawableWidth / moduleCount;
        var textAreaHeight = options.ShowHumanReadableText ? Math.Max(24f, height * 0.22f) : 0f;
        var barHeight = Math.Max(16f, height - topPadding - bottomPadding - textAreaHeight);

        var pathData = new StringBuilder(moduleCount * 8);
        var x = 0;
        while (x < moduleCount)
        {
            if (encoded.Matrix[x, 0])
            {
                var start = x;
                while (x < moduleCount && encoded.Matrix[x, 0]) x++;
                var rectX = sidePadding + start * moduleWidth;
                var rectW = (x - start) * moduleWidth;
                pathData.Append('M')
                        .Append(FormatNum(rectX))
                        .Append(',')
                        .Append(FormatNum(topPadding))
                        .Append('h')
                        .Append(FormatNum(rectW))
                        .Append('v')
                        .Append(FormatNum(barHeight))
                        .Append("h-")
                        .Append(FormatNum(rectW))
                        .Append('z');
            }
            else
            {
                x++;
            }
        }

        var sb = new StringBuilder();
        sb.AppendLine("""<?xml version="1.0" encoding="UTF-8"?>""");
        sb.AppendLine($"""<svg xmlns="http://www.w3.org/2000/svg" version="1.1" width="{width}" height="{height}" viewBox="0 0 {width} {height}">""");
        if (!options.TransparentBackground)
        {
            var bgHex = ColorParser.ToHexRgb(ColorParser.ParseOrDefault(options.BackgroundColor, Color.White));
            sb.AppendLine($"""  <rect width="{width}" height="{height}" fill="{bgHex}"/>""");
        }
        if (pathData.Length > 0)
        {
            sb.AppendLine($"""  <path fill="{fgHex}" shape-rendering="crispEdges" d="{pathData}"/>""");
        }
        if (options.ShowHumanReadableText)
        {
            var fontSize = Math.Clamp(textAreaHeight * 0.72f, 12f, width / 12f);
            var baselineY = topPadding + barHeight + textAreaHeight * 0.78f;
            sb.AppendLine($"""  <text x="{FormatNum(width / 2f)}" y="{FormatNum(baselineY)}" fill="{fgHex}" font-family="monospace, sans-serif" font-size="{FormatNum(fontSize)}" text-anchor="middle" letter-spacing="1.2">{EscapeXml(encoded.HumanReadableLabel)}</text>""");
        }
        sb.Append("</svg>");
        return sb.ToString();
    }

    public static Task SaveQrAsync(string content, QrGenerationOptions options, ExportFormat format, string filePath) =>
        Task.Run(() =>
        {
            EnsureParentDirectory(filePath);
            switch (format)
            {
                case ExportFormat.Svg:
                    var matrix = CodeGeneratorService.EncodeQrMatrix(content, options.ErrorCorrection);
                    File.WriteAllText(filePath, BuildQrSvg(matrix, options), new UTF8Encoding(false));
                    break;

                case ExportFormat.Png:
                    using (var bmp = CodeGeneratorService.RenderQrBitmap(CodeGeneratorService.EncodeQrMatrix(content, options.ErrorCorrection), options))
                    {
                        bmp.Save(filePath, ImageFormat.Png);
                    }
                    break;

                case ExportFormat.Jpeg:
                    var solidOptions = options with { TransparentBackground = false };
                    using (var bmp = CodeGeneratorService.RenderQrBitmap(CodeGeneratorService.EncodeQrMatrix(content, solidOptions.ErrorCorrection), solidOptions))
                    {
                        SaveJpeg(bmp, filePath, ColorParser.ParseOrDefault(solidOptions.BackgroundColor, Color.White));
                    }
                    break;
            }
        });

    public static Task SaveBarcodeAsync(string content, BarcodeGenerationOptions options, ExportFormat format, string filePath) =>
        Task.Run(() =>
        {
            EnsureParentDirectory(filePath);
            var encoded = CodeGeneratorService.EncodeBarcodeMatrix(content, options.Format);
            switch (format)
            {
                case ExportFormat.Svg:
                    File.WriteAllText(filePath, BuildBarcodeSvg(encoded, options), new UTF8Encoding(false));
                    break;

                case ExportFormat.Png:
                    using (var bmp = CodeGeneratorService.RenderBarcodeBitmap(encoded, options))
                    {
                        bmp.Save(filePath, ImageFormat.Png);
                    }
                    break;

                case ExportFormat.Jpeg:
                    var solidOptions = options with { TransparentBackground = false };
                    using (var bmp = CodeGeneratorService.RenderBarcodeBitmap(encoded, solidOptions))
                    {
                        SaveJpeg(bmp, filePath, ColorParser.ParseOrDefault(solidOptions.BackgroundColor, Color.White));
                    }
                    break;
            }
        });

    public static string EscapeXml(string input)
    {
        if (string.IsNullOrEmpty(input)) return string.Empty;
        var sb = new StringBuilder(input.Length);
        foreach (var ch in input)
        {
            sb.Append(ch switch
            {
                '&' => "&amp;",
                '<' => "&lt;",
                '>' => "&gt;",
                '"' => "&quot;",
                '\'' => "&apos;",
                _ => ch.ToString()
            });
        }
        return sb.ToString();
    }

    private static void SaveJpeg(Bitmap source, string filePath, Color solidBackground)
    {
        var opaqueBg = Color.FromArgb(255, solidBackground.R, solidBackground.G, solidBackground.B);
        using var flattened = new Bitmap(source.Width, source.Height, PixelFormat.Format24bppRgb);
        using (var g = Graphics.FromImage(flattened))
        {
            g.Clear(opaqueBg);
            g.DrawImage(source, 0, 0, source.Width, source.Height);
        }

        var jpegCodec = ImageCodecInfo.GetImageEncoders().First(c => c.FormatID == ImageFormat.Jpeg.Guid);
        using var encoderParams = new EncoderParameters(1);
        encoderParams.Param[0] = new EncoderParameter(System.Drawing.Imaging.Encoder.Quality, JpegQuality);
        flattened.Save(filePath, jpegCodec, encoderParams);
    }

    private static void EnsureParentDirectory(string filePath)
    {
        var dir = Path.GetDirectoryName(filePath);
        if (!string.IsNullOrWhiteSpace(dir))
        {
            Directory.CreateDirectory(dir);
        }
    }

    private static string FormatNum(float value) =>
        value.ToString("0.##", CultureInfo.InvariantCulture);
}
