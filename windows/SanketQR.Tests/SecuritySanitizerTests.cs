using SanketQR.Services;
using Xunit;

namespace SanketQR.Tests;

public sealed class SecuritySanitizerTests
{
    [Fact]
    public void CleanHttpsUrl_IsAllowedWithoutWarnings()
    {
        var report = SecuritySanitizer.AnalyzeUrl("https://www.satishyadav.in/sanket");
        Assert.True(report.IsAllowedForLaunch);
        Assert.True(report.IsHttps);
        Assert.False(report.IsSuspicious);
        Assert.False(report.HasWarning);
    }

    [Fact]
    public void HttpUrl_IsAllowedButFlaggedWithWarning()
    {
        var report = SecuritySanitizer.AnalyzeUrl("http://example.com");
        Assert.True(report.IsAllowedForLaunch);
        Assert.False(report.IsHttps);
        Assert.False(report.IsSuspicious);
        Assert.True(report.HasWarning);
    }

    [Theory]
    [InlineData("javascript:alert(1)")]
    [InlineData("JAVASCRIPT:alert(1)")]
    [InlineData("file:///C:/Windows/System32/cmd.exe")]
    [InlineData("cmd:whoami")]
    [InlineData("powershell:-Command Get-Process")]
    [InlineData("ms-msdt:/id PCWDiagnostic")]
    [InlineData("data:text/html,<script>alert(1)</script>")]
    [InlineData("vbscript:msgbox(1)")]
    public void DangerousSchemes_AreBlockedAndFlaggedSuspicious(string candidate)
    {
        var report = SecuritySanitizer.AnalyzeUrl(candidate);
        Assert.False(report.IsAllowedForLaunch);
        Assert.True(report.IsSuspicious);
        Assert.True(report.HasWarning);
        Assert.False(SecuritySanitizer.TryLaunchConfirmedUrl(candidate, out var error));
        Assert.NotNull(error);
    }

    [Fact]
    public void UserinfoPunycodeAndRawIp_AreFlaggedSuspicious()
    {
        Assert.True(SecuritySanitizer.AnalyzeUrl("https://bank.com@evil.test/login").IsSuspicious);
        Assert.True(SecuritySanitizer.AnalyzeUrl("https://xn--pple-43d.com").IsSuspicious);
        Assert.True(SecuritySanitizer.AnalyzeUrl("https://192.168.1.10/admin").IsSuspicious);
    }

    [Fact]
    public void BlankControlCharsAndBidiOverrides_AreHandledSafely()
    {
        Assert.False(SecuritySanitizer.AnalyzeUrl("   ").IsAllowedForLaunch);
        Assert.False(SecuritySanitizer.AnalyzeUrl("https://example.com/\r\nHeader").IsAllowedForLaunch);
        Assert.Equal("https://safe.comtxt.exe", SecuritySanitizer.SanitizeDisplayText("https://safe.com\u202Etxt.exe\u0007"));
    }
}
