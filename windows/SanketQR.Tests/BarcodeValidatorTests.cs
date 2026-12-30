using SanketQR.Services;
using Xunit;

namespace SanketQR.Tests;

public sealed class BarcodeValidatorTests
{
    [Fact]
    public void Ean13_CalculatesCheckDigitAndValidatesFullCode()
    {
        Assert.Equal(1, BarcodeValidator.CalculateEan13CheckDigit("400638133393"));
        Assert.Equal(0, BarcodeValidator.CalculateEan13CheckDigit("000000000000"));

        var auto = BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Ean13, "400638133393");
        Assert.True(auto.IsValid);
        Assert.Equal("4006381333931", auto.NormalizedContent);
        Assert.Equal(1, auto.CheckDigit);

        Assert.True(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Ean13, "4006381333931").IsValid);
        Assert.False(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Ean13, "4006381333932").IsValid);
        Assert.False(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Ean13, "12345").IsValid);
        Assert.False(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Ean13, "40063813339A").IsValid);
    }

    [Fact]
    public void UpcA_CalculatesCheckDigitAndValidatesFullCode()
    {
        Assert.Equal(2, BarcodeValidator.CalculateUpcACheckDigit("03600029145"));
        Assert.Equal(0, BarcodeValidator.CalculateUpcACheckDigit("00000000000"));

        var auto = BarcodeValidator.Validate(BarcodeValidator.BarcodeType.UpcA, "03600029145");
        Assert.True(auto.IsValid);
        Assert.Equal("036000291452", auto.NormalizedContent);

        Assert.True(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.UpcA, "036000291452").IsValid);
        Assert.False(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.UpcA, "036000291459").IsValid);
        Assert.False(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.UpcA, "0360002914").IsValid);
    }

    [Fact]
    public void Ean8_CalculatesCheckDigitAndValidatesFullCode()
    {
        Assert.Equal(4, BarcodeValidator.CalculateEan8CheckDigit("9638507"));
        Assert.Equal(0, BarcodeValidator.CalculateEan8CheckDigit("0000000"));

        var auto = BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Ean8, "9638507");
        Assert.True(auto.IsValid);
        Assert.Equal("96385074", auto.NormalizedContent);

        Assert.True(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Ean8, "96385074").IsValid);
        Assert.False(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Ean8, "96385075").IsValid);
    }

    [Fact]
    public void Code128_AcceptsPrintableAsciiAndRejectsInvalidChars()
    {
        Assert.True(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Code128, "Sanket-2026!").IsValid);
        Assert.False(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Code128, "").IsValid);
        Assert.False(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Code128, "line1\nline2").IsValid);
        Assert.False(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Code128, "₹100").IsValid);
    }

    [Fact]
    public void Code39_AcceptsAllowedUppercaseSetAndRejectsOthers()
    {
        Assert.True(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Code39, "ABC-123. $/+%").IsValid);
        Assert.False(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Code39, "lowercase").IsValid);
        Assert.False(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Code39, "ABC*123").IsValid);
        Assert.False(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Code39, "").IsValid);
    }

    [Fact]
    public void Itf_RequiresEvenNumberOfDigitsOnly()
    {
        Assert.True(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Itf, "00").IsValid);
        Assert.True(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Itf, "123456").IsValid);
        Assert.False(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Itf, "12345").IsValid);
        Assert.False(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Itf, "12A4").IsValid);
        Assert.False(BarcodeValidator.Validate(BarcodeValidator.BarcodeType.Itf, "").IsValid);
    }

    [Fact]
    public void ValidateByKey_ReturnsNullForUnknownFormat()
    {
        Assert.Null(BarcodeValidator.Validate("QR_CODE", "hello"));
        Assert.True(BarcodeValidator.Validate("ean-13", "4006381333931")!.IsValid);
    }
}
