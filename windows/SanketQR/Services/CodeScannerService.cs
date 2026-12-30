using System.Drawing;
using System.IO;
using System.Windows.Media.Imaging;
using SanketQR.Models;
using ZXing;
using ZXing.Common;
using ZXing.Windows.Compatibility;

namespace SanketQR.Services;

public enum ScanFilter
{
    All,
    QrOnly,
    BarcodeOnly
}

public sealed record ScanDecodedResult(
    string RawText,
    string FormatKey,
    ParsedPayload Payload);

/// <summary>
/// Offline QR Code &amp; 1D Barcode decoder powered by ZXing.Net.
/// Supports image files, WPF BitmapSource (clipboard Ctrl+V), and webcam Bitmap frames.
/// </summary>
public static class CodeScannerService
{
    private static readonly BarcodeFormat[] BarcodeFormats =
    [
        BarcodeFormat.EAN_13,
        BarcodeFormat.UPC_A,
        BarcodeFormat.EAN_8,
        BarcodeFormat.CODE_128,
        BarcodeFormat.CODE_39,
        BarcodeFormat.ITF
    ];

    private static readonly BarcodeFormat[] AllFormats =
    [
        BarcodeFormat.QR_CODE,
        BarcodeFormat.EAN_13,
        BarcodeFormat.UPC_A,
        BarcodeFormat.EAN_8,
        BarcodeFormat.CODE_128,
        BarcodeFormat.CODE_39,
        BarcodeFormat.ITF
    ];

    public static Task<ScanDecodedResult?> DecodeFileAsync(string filePath, ScanFilter filter = ScanFilter.All) =>
        Task.Run(() =>
        {
            if (string.IsNullOrWhiteSpace(filePath) || !File.Exists(filePath))
            {
                return null;
            }

            using var stream = File.OpenRead(filePath);
            using var bitmap = new Bitmap(stream);
            return DecodeBitmap(bitmap, filter);
        });

    public static Task<ScanDecodedResult?> DecodeBitmapSourceAsync(BitmapSource source, ScanFilter filter = ScanFilter.All)
    {
        ArgumentNullException.ThrowIfNull(source);

        // Encode WPF BitmapSource to PNG bytes on the calling thread (if not frozen), then decode off-thread.
        byte[] pngBytes;
        using (var ms = new MemoryStream())
        {
            var encoder = new PngBitmapEncoder();
            encoder.Frames.Add(BitmapFrame.Create(source));
            encoder.Save(ms);
            pngBytes = ms.ToArray();
        }

        return Task.Run(() =>
        {
            using var ms = new MemoryStream(pngBytes);
            using var bitmap = new Bitmap(ms);
            return DecodeBitmap(bitmap, filter);
        });
    }

    public static ScanDecodedResult? DecodeBitmap(Bitmap bitmap, ScanFilter filter = ScanFilter.All)
    {
        ArgumentNullException.ThrowIfNull(bitmap);

        var reader = new BarcodeReader
        {
            AutoRotate = true,
            Options = new DecodingOptions
            {
                TryHarder = true,
                TryInverted = true,
                PossibleFormats = filter switch
                {
                    ScanFilter.QrOnly => [BarcodeFormat.QR_CODE],
                    ScanFilter.BarcodeOnly => BarcodeFormats,
                    _ => AllFormats
                }
            }
        };

        var result = reader.Decode(bitmap);
        if (result is null || string.IsNullOrWhiteSpace(result.Text))
        {
            return null;
        }

        var barcodeHint = MapToBarcodeHint(result.BarcodeFormat);
        var parsed = PayloadParser.Parse(result.Text, barcodeHint);
        return new ScanDecodedResult(result.Text, barcodeHint ?? parsed.Format, parsed);
    }

    private static string? MapToBarcodeHint(BarcodeFormat format) => format switch
    {
        BarcodeFormat.EAN_13 => HistoryEntry.FormatEan13,
        BarcodeFormat.UPC_A => HistoryEntry.FormatUpcA,
        BarcodeFormat.EAN_8 => HistoryEntry.FormatEan8,
        BarcodeFormat.CODE_128 => HistoryEntry.FormatCode128,
        BarcodeFormat.CODE_39 => HistoryEntry.FormatCode39,
        BarcodeFormat.ITF => HistoryEntry.FormatItf,
        _ => null
    };
}
