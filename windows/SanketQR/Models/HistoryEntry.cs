namespace SanketQR.Models;

/// <summary>
/// Local SQLite history record for scanned and generated QR codes / 1D barcodes.
/// </summary>
public sealed class HistoryEntry
{
    public const string ModeQr = "QR";
    public const string ModeBarcode = "BARCODE";

    public const string DirectionScanned = "SCANNED";
    public const string DirectionGenerated = "GENERATED";

    public const string FormatUrl = "URL";
    public const string FormatText = "TEXT";
    public const string FormatWifi = "WIFI";
    public const string FormatUpi = "UPI";
    public const string FormatVCard = "VCARD";
    public const string FormatEmail = "EMAIL";
    public const string FormatSms = "SMS";
    public const string FormatPhone = "PHONE";

    public const string FormatEan13 = "EAN_13";
    public const string FormatUpcA = "UPC_A";
    public const string FormatEan8 = "EAN_8";
    public const string FormatCode128 = "CODE_128";
    public const string FormatCode39 = "CODE_39";
    public const string FormatItf = "ITF";

    public long Id { get; set; }
    public string Mode { get; set; } = ModeQr;
    public string Direction { get; set; } = DirectionScanned;
    public string Format { get; set; } = FormatText;
    public string RawContent { get; set; } = string.Empty;
    public string Timestamp { get; set; } = DateTimeOffset.UtcNow.ToString("O");
}
