using System.IO;
using Microsoft.Data.Sqlite;
using SanketQR.Models;
using SanketQR.Services;
using Xunit;

namespace SanketQR.Tests;

public sealed class CoreEngineTests : IDisposable
{
    private readonly string _tempDir;

    public CoreEngineTests()
    {
        _tempDir = Path.Combine(Path.GetTempPath(), "SanketCoreTests_" + Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(_tempDir);
    }

    public void Dispose()
    {
        SqliteConnection.ClearAllPools();
        if (Directory.Exists(_tempDir))
        {
            Directory.Delete(_tempDir, recursive: true);
        }
    }

    [Fact]
    public void HistoryRepository_SupportsCrudFilterAndResistsSqlInjection()
    {
        var dbPath = Path.Combine(_tempDir, "history.db");
        var repo = new HistoryRepository(dbPath, disablePooling: true);

        var qrId = repo.Insert(new HistoryEntry
        {
            Mode = HistoryEntry.ModeQr,
            Direction = HistoryEntry.DirectionScanned,
            Format = HistoryEntry.FormatUrl,
            RawContent = "https://www.satishyadav.in"
        });
        repo.Insert(new HistoryEntry
        {
            Mode = HistoryEntry.ModeBarcode,
            Direction = HistoryEntry.DirectionGenerated,
            Format = HistoryEntry.FormatEan13,
            RawContent = "4006381333931"
        });

        Assert.Equal(2, repo.GetAll().Count);
        Assert.Single(repo.SearchAndFilter("satish", HistoryEntry.DirectionScanned, HistoryEntry.ModeQr));
        Assert.Single(repo.SearchAndFilter(null, HistoryEntry.DirectionGenerated, HistoryEntry.ModeBarcode));

        // Parameterized queries must treat injection payload as literal text.
        Assert.Empty(repo.SearchAndFilter("' OR 1=1 --", null, null));

        Assert.True(repo.DeleteById(qrId));
        Assert.Single(repo.GetAll());

        Assert.Equal(1, repo.ClearAll());
        Assert.Empty(repo.GetAll());
    }

    [Fact]
    public void CodeGeneratorAndScanner_RoundTripQrAndEan13Bitmaps()
    {
        var qrMatrix = CodeGeneratorService.EncodeQrMatrix("https://www.satishyadav.in", QrEcLevel.M);
        using var qrBitmap = CodeGeneratorService.RenderQrBitmap(qrMatrix, new QrGenerationOptions(SizePx: 512));
        var decodedQr = CodeScannerService.DecodeBitmap(qrBitmap, ScanFilter.QrOnly);
        Assert.NotNull(decodedQr);
        Assert.Equal("https://www.satishyadav.in", decodedQr.RawText);

        var barcodeData = CodeGeneratorService.EncodeBarcodeMatrix("400638133393", BarcodeValidator.BarcodeType.Ean13);
        using var barBitmap = CodeGeneratorService.RenderBarcodeBitmap(barcodeData, new BarcodeGenerationOptions(WidthPx: 800, HeightPx: 320));
        var decodedBar = CodeScannerService.DecodeBitmap(barBitmap, ScanFilter.BarcodeOnly);
        Assert.NotNull(decodedBar);
        Assert.Equal("4006381333931", decodedBar.RawText);
    }
}
