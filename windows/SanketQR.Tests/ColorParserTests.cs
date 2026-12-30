using SanketQR.Services;
using Xunit;

namespace SanketQR.Tests;

public sealed class ColorParserTests
{
    [Fact]
    public void ParsesHexFormatsIncludingShortAndArgb()
    {
        Assert.True(ColorParser.TryParseColor("#6F4E37", out var coffee));
        Assert.Equal(255, coffee.A);
        Assert.Equal("#6F4E37", ColorParser.ToHexRgb(coffee));

        Assert.True(ColorParser.TryParseColor("#abc", out var shortHex));
        Assert.Equal("#AABBCC", ColorParser.ToHexRgb(shortHex));

        Assert.True(ColorParser.TryParseColor("355c7d", out var bareHex));
        Assert.Equal("#355C7D", ColorParser.ToHexRgb(bareHex));

        Assert.True(ColorParser.TryParseColor("#80FF0000", out var argb));
        Assert.Equal(128, argb.A);
        Assert.Equal(255, argb.R);

        Assert.False(ColorParser.TryParseColor("#12345", out _));
        Assert.False(ColorParser.TryParseColor("#ZZZZZZ", out _));
        Assert.False(ColorParser.TryParseColor("", out _));
    }

    [Fact]
    public void ParsesNamedHtmlCssColorsAndTransparent()
    {
        Assert.True(ColorParser.TryParseColor("Navy", out var navy));
        Assert.Equal("#000080", ColorParser.ToHexRgb(navy));

        Assert.True(ColorParser.TryParseColor("crimson", out var crimson));
        Assert.Equal("#DC143C", ColorParser.ToHexRgb(crimson));

        Assert.True(ColorParser.TryParseColor("SlateBlue", out var slate));
        Assert.Equal(255, slate.A);

        Assert.True(ColorParser.TryParseColor("transparent", out var transparent));
        Assert.Equal(0, transparent.A);

        Assert.False(ColorParser.TryParseColor("not-a-css-color", out _));
    }

    [Fact]
    public void RgbToHslAndBack_IsAccurate()
    {
        // Pure red: (255, 0, 0) -> H=0, S=1, L=0.5
        var (h, s, l) = ColorParser.RgbToHsl(255, 0, 0);
        Assert.InRange(h, 0.0, 0.5);
        Assert.InRange(s, 0.99, 1.01);
        Assert.InRange(l, 0.49, 0.51);

        // Roasted Coffee #6F4E37 -> round-trip back to RGB within ±1
        var (ch, cs, cl) = ColorParser.RgbToHsl(0x6F, 0x4E, 0x37);
        var (rr, gg, bb) = ColorParser.HslToRgb(ch, cs, cl);
        Assert.InRange(rr, 0x6E, 0x70);
        Assert.InRange(gg, 0x4D, 0x4F);
        Assert.InRange(bb, 0x36, 0x38);

        // Pure gray: S=0
        var (_, gs, gl) = ColorParser.RgbToHsl(128, 128, 128);
        Assert.InRange(gs, 0.0, 0.001);
        Assert.InRange(gl, 0.49, 0.51);
    }
}
