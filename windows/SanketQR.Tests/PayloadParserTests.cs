using SanketQR.Models;
using SanketQR.Services;
using Xunit;

namespace SanketQR.Tests;

public sealed class PayloadParserTests
{
    [Fact]
    public void ParsesHttpsHttpAndSuspiciousUrls()
    {
        var https = Assert.IsType<ParsedPayload.Url>(PayloadParser.Parse("https://www.satishyadav.in"));
        Assert.True(https.IsHttps);
        Assert.False(https.IsSuspicious);
        Assert.True(https.IsAllowedForLaunch);

        var http = Assert.IsType<ParsedPayload.Url>(PayloadParser.Parse("http://example.com"));
        Assert.False(http.IsHttps);
        Assert.True(http.HasWarning);

        var js = Assert.IsType<ParsedPayload.Url>(PayloadParser.Parse("javascript:alert(1)"));
        Assert.True(js.IsSuspicious);
        Assert.False(js.IsAllowedForLaunch);
    }

    [Fact]
    public void ParsesPlainText()
    {
        var text = Assert.IsType<ParsedPayload.Text>(PayloadParser.Parse("Offline desktop note"));
        Assert.Equal("Offline desktop note", text.Raw);
    }

    [Fact]
    public void ParsesWifiWithEscapedDelimitersAndOpenNetwork()
    {
        var wifi = Assert.IsType<ParsedPayload.Wifi>(
            PayloadParser.Parse("WIFI:T:WPA;S:My\\;Cafe\\:Net;P:pass\\\\word;H:true;;"));
        Assert.Equal("WPA", wifi.AuthType);
        Assert.Equal("My;Cafe:Net", wifi.Ssid);
        Assert.Equal("pass\\word", wifi.Password);
        Assert.True(wifi.IsHidden);

        var open = Assert.IsType<ParsedPayload.Wifi>(PayloadParser.Parse("WIFI:T:nopass;S:GuestWiFi;;"));
        Assert.Equal("GuestWiFi", open.Ssid);
        Assert.Equal("nopass", open.AuthType);
        Assert.Equal(string.Empty, open.Password);
    }

    [Fact]
    public void ParsesUpiPaymentPayload()
    {
        var upi = Assert.IsType<ParsedPayload.Upi>(
            PayloadParser.Parse("upi://pay?pa=coffee@upi&pn=Coffee%20Shop&am=150.00&cu=INR&tn=Latte"));
        Assert.Equal("coffee@upi", upi.PayeeAddress);
        Assert.Equal("Coffee Shop", upi.PayeeName);
        Assert.Equal("150.00", upi.Amount);
        Assert.Equal("INR", upi.Currency);
        Assert.Equal("Latte", upi.TransactionNote);
    }

    [Fact]
    public void ParsesVCardWithFullNameAndStructuredNameFallback()
    {
        var full = Assert.IsType<ParsedPayload.VCard>(PayloadParser.Parse(
            "BEGIN:VCARD\nVERSION:3.0\nFN:Satish Yadav\nORG:Sanket\nTITLE:SDE\nTEL;TYPE=CELL:+919738330729\nEMAIL:hello@satishyadav.in\nURL:https://www.satishyadav.in\nADR:;;MG Road;Pune;MH;411001;India\nEND:VCARD"));
        Assert.Equal("Satish Yadav", full.FullName);
        Assert.Equal("Sanket", full.Organization);
        Assert.Equal("SDE", full.Title);
        Assert.Equal(new[] { "+919738330729" }, full.Phones);
        Assert.Equal(new[] { "hello@satishyadav.in" }, full.Emails);
        Assert.Equal(new[] { "https://www.satishyadav.in" }, full.Websites);
        Assert.Contains("Pune", full.Address);

        var nOnly = Assert.IsType<ParsedPayload.VCard>(
            PayloadParser.Parse("BEGIN:VCARD\nVERSION:3.0\nN:Yadav;Satish;;;\nEND:VCARD"));
        Assert.Equal("Satish Yadav", nOnly.FullName);
    }

    [Fact]
    public void ParsesEmailSmsAndPhoneAndPreservesPlus()
    {
        var email = Assert.IsType<ParsedPayload.Email>(
            PayloadParser.Parse("mailto:user+tag@example.com?cc=c@example.com&subject=Hello&body=Hi%20there"));
        Assert.Equal(new[] { "user+tag@example.com" }, email.Recipients);
        Assert.Equal(new[] { "c@example.com" }, email.Cc);
        Assert.Equal("Hello", email.Subject);
        Assert.Equal("Hi there", email.Body);

        var smsto = Assert.IsType<ParsedPayload.Sms>(PayloadParser.Parse("smsto:+919738330729:Meet at 6"));
        Assert.Equal(new[] { "+919738330729" }, smsto.Recipients);
        Assert.Equal("Meet at 6", smsto.Body);

        var smsQuery = Assert.IsType<ParsedPayload.Sms>(PayloadParser.Parse("sms:+919738330729?body=See%20you"));
        Assert.Equal(new[] { "+919738330729" }, smsQuery.Recipients);
        Assert.Equal("See you", smsQuery.Body);

        var phone = Assert.IsType<ParsedPayload.Phone>(PayloadParser.Parse("tel:+919738330729"));
        Assert.Equal("+919738330729", phone.PhoneNumber);
    }

    [Fact]
    public void ParsesBarcodesWithHintAndAutoDetectsValidEan13()
    {
        var hinted = Assert.IsType<ParsedPayload.Barcode>(
            PayloadParser.Parse("ABC-123", HistoryEntry.FormatCode39));
        Assert.Equal(HistoryEntry.FormatCode39, hinted.BarcodeFormatKey);
        Assert.True(hinted.IsValidFormat);

        var autoEan = Assert.IsType<ParsedPayload.Barcode>(PayloadParser.Parse("4006381333931"));
        Assert.Equal(HistoryEntry.FormatEan13, autoEan.BarcodeFormatKey);
        Assert.True(autoEan.IsValidFormat);
    }
}
