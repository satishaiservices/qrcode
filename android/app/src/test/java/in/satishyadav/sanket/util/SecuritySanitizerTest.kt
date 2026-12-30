package `in`.satishyadav.sanket.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecuritySanitizerTest {

    @Test
    fun `clean HTTPS URL is allowed without warnings`() {
        val report = SecuritySanitizer.analyzeUrl("https://satishyadav.in/sanket")
        assertTrue(report.isAllowedForLaunch)
        assertTrue(report.isHttps)
        assertFalse(report.isSuspicious)
        assertFalse(report.hasWarning)
        assertTrue(SecuritySanitizer.isStrictHttpsUrl("https://satishyadav.in/sanket"))
    }

    @Test
    fun `HTTP URL is allowed but flagged with warning`() {
        val report = SecuritySanitizer.analyzeUrl("http://example.com")
        assertTrue(report.isAllowedForLaunch)
        assertFalse(report.isHttps)
        assertFalse(report.isSuspicious)
        assertTrue(report.hasWarning)
    }

    @Test
    fun `dangerous schemes are blocked and flagged suspicious`() {
        val schemes = listOf(
            "javascript:alert(1)",
            "JAVASCRIPT:alert(1)",
            "data:text/html,<script>alert(1)</script>",
            "file:///etc/passwd",
            "vbscript:msgbox(1)",
            "intent://scan/#Intent;scheme=app;end",
            "content://com.example.provider/data"
        )
        for (candidate in schemes) {
            val report = SecuritySanitizer.analyzeUrl(candidate)
            assertFalse("Expected blocked: $candidate", report.isAllowedForLaunch)
            assertTrue("Expected suspicious: $candidate", report.isSuspicious)
            assertTrue("Expected warning: $candidate", report.hasWarning)
        }
    }

    @Test
    fun `userinfo punycode and raw IP HTTPS URLs are flagged suspicious`() {
        val userinfo = SecuritySanitizer.analyzeUrl("https://bank.com@evil.example/login")
        assertTrue(userinfo.isAllowedForLaunch)
        assertTrue(userinfo.isSuspicious)
        assertTrue(userinfo.hasWarning)

        val punycode = SecuritySanitizer.analyzeUrl("https://xn--pple-43d.com")
        assertTrue(punycode.isSuspicious)
        assertTrue(punycode.hasWarning)

        val rawIp = SecuritySanitizer.analyzeUrl("https://192.168.1.10/setup")
        assertTrue(rawIp.isSuspicious)
        assertTrue(rawIp.hasWarning)
    }

    @Test
    fun `sanitizeDisplayText strips control and bidi override chars`() {
        val dirty = "https://safe.com\u202Etxt.exe\u0007"
        assertEquals("https://safe.comtxt.exe", SecuritySanitizer.sanitizeDisplayText(dirty))
    }

    @Test
    fun `blank and control character URLs are blocked and suspicious`() {
        val blank = SecuritySanitizer.analyzeUrl("   ")
        assertFalse(blank.isAllowedForLaunch)
        assertTrue(blank.isSuspicious)

        val ctrl = SecuritySanitizer.analyzeUrl("https://example.com/\r\nInjected")
        assertFalse(ctrl.isAllowedForLaunch)
        assertTrue(ctrl.isSuspicious)
    }
}
