using System.Xml.Linq;
using SanketQR.Services;
using Xunit;

namespace SanketQR.Tests;

public sealed class SvgExporterTests
{
    [Fact]
    public void QrSvg_IncludesSolidRectByDefaultAndOmitsWhenTransparent()
    {
        var matrix = CodeGeneratorService.EncodeQrMatrix("https://www.satishyadav.in", QrEcLevel.M);

        var solid = ExportService.BuildQrSvg(matrix, new QrGenerationOptions(
            SizePx: 512,
            QuietZoneMargin: 4,
            ForegroundColor: "#6F4E37",
            BackgroundColor: "#F8F3ED",
            TransparentBackground: false));

        Assert.Contains("<rect ", solid);
        Assert.Contains("fill=\"#F8F3ED\"", solid);
        Assert.Contains("fill=\"#6F4E37\"", solid);
        Assert.Contains("shape-rendering=\"crispEdges\"", solid);
        Assert.Equal("svg", XDocument.Parse(solid).Root?.Name.LocalName);

        var transparent = ExportService.BuildQrSvg(matrix, new QrGenerationOptions(TransparentBackground: true));
        Assert.DoesNotContain("<rect ", transparent);
        Assert.Equal("svg", XDocument.Parse(transparent).Root?.Name.LocalName);
    }

    [Fact]
    public void BarcodeSvg_RendersTextToggleAndTransparentBackground()
    {
        var encoded = CodeGeneratorService.EncodeBarcodeMatrix("400638133393", BarcodeValidator.BarcodeType.Ean13);

        var withText = ExportService.BuildBarcodeSvg(encoded, new BarcodeGenerationOptions(
            Format: BarcodeValidator.BarcodeType.Ean13,
            ShowHumanReadableText: true,
            TransparentBackground: false));
        Assert.Contains("<rect ", withText);
        Assert.Contains("<text ", withText);
        Assert.Contains("4  006381  333931", withText);
        Assert.Equal("svg", XDocument.Parse(withText).Root?.Name.LocalName);

        var noTextTransparent = ExportService.BuildBarcodeSvg(encoded, new BarcodeGenerationOptions(
            Format: BarcodeValidator.BarcodeType.Ean13,
            ShowHumanReadableText: false,
            TransparentBackground: true));
        Assert.DoesNotContain("<rect ", noTextTransparent);
        Assert.DoesNotContain("<text ", noTextTransparent);
        Assert.Equal("svg", XDocument.Parse(noTextTransparent).Root?.Name.LocalName);
    }

    [Fact]
    public void Code128Svg_EscapesXmlSpecialCharactersInText()
    {
        var encoded = CodeGeneratorService.EncodeBarcodeMatrix("A&B<C>\"D'", BarcodeValidator.BarcodeType.Code128);
        var svg = ExportService.BuildBarcodeSvg(encoded, new BarcodeGenerationOptions(
            Format: BarcodeValidator.BarcodeType.Code128,
            ShowHumanReadableText: true));

        Assert.Contains("A&amp;B&lt;C&gt;&quot;D&apos;", svg);
        Assert.Equal("svg", XDocument.Parse(svg).Root?.Name.LocalName);
    }
}
