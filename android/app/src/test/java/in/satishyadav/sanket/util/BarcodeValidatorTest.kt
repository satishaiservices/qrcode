package `in`.satishyadav.sanket.util

import `in`.satishyadav.sanket.util.BarcodeValidator.BarcodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BarcodeValidatorTest {

    @Test
    fun `EAN-13 calculates check digit for 12 digits and validates 13 digits`() {
        assertEquals(1, BarcodeValidator.calculateEan13CheckDigit("400638133393"))

        val autoResult = BarcodeValidator.validate(BarcodeFormat.EAN_13, "400638133393")
        assertTrue(autoResult.isValid)
        assertEquals("4006381333931", autoResult.normalizedContent)
        assertEquals(1, autoResult.checkDigit)

        val validFull = BarcodeValidator.validate(BarcodeFormat.EAN_13, "4006381333931")
        assertTrue(validFull.isValid)

        val badCheck = BarcodeValidator.validate(BarcodeFormat.EAN_13, "4006381333932")
        assertFalse(badCheck.isValid)
        assertEquals(1, badCheck.checkDigit)

        assertFalse(BarcodeValidator.validate(BarcodeFormat.EAN_13, "12345").isValid)
        assertFalse(BarcodeValidator.validate(BarcodeFormat.EAN_13, "40063813339A").isValid)
    }

    @Test
    fun `UPC-A calculates check digit for 11 digits and validates 12 digits`() {
        assertEquals(2, BarcodeValidator.calculateUpcACheckDigit("03600029145"))

        val autoResult = BarcodeValidator.validate(BarcodeFormat.UPC_A, "03600029145")
        assertTrue(autoResult.isValid)
        assertEquals("036000291452", autoResult.normalizedContent)
        assertEquals(2, autoResult.checkDigit)

        assertTrue(BarcodeValidator.validate(BarcodeFormat.UPC_A, "036000291452").isValid)
        assertFalse(BarcodeValidator.validate(BarcodeFormat.UPC_A, "036000291459").isValid)
        assertFalse(BarcodeValidator.validate(BarcodeFormat.UPC_A, "0360002914").isValid)
    }

    @Test
    fun `EAN-8 calculates check digit for 7 digits and validates 8 digits`() {
        assertEquals(4, BarcodeValidator.calculateEan8CheckDigit("9638507"))

        val autoResult = BarcodeValidator.validate(BarcodeFormat.EAN_8, "9638507")
        assertTrue(autoResult.isValid)
        assertEquals("96385074", autoResult.normalizedContent)
        assertEquals(4, autoResult.checkDigit)

        assertTrue(BarcodeValidator.validate(BarcodeFormat.EAN_8, "96385074").isValid)
        assertFalse(BarcodeValidator.validate(BarcodeFormat.EAN_8, "96385075").isValid)
    }

    @Test
    fun `Code 128 accepts variable printable ASCII and rejects empty or non-ASCII`() {
        assertTrue(BarcodeValidator.validate(BarcodeFormat.CODE_128, "Sanket-2026!").isValid)
        assertFalse(BarcodeValidator.validate(BarcodeFormat.CODE_128, "").isValid)
        assertFalse(BarcodeValidator.validate(BarcodeFormat.CODE_128, "hello\nworld").isValid)
        assertFalse(BarcodeValidator.validate(BarcodeFormat.CODE_128, "₹100").isValid)
    }

    @Test
    fun `Code 39 accepts uppercase digits and allowed symbols only`() {
        assertTrue(BarcodeValidator.validate(BarcodeFormat.CODE_39, "ABC-123. $/+%").isValid)
        assertFalse(BarcodeValidator.validate(BarcodeFormat.CODE_39, "abc123").isValid)
        assertFalse(BarcodeValidator.validate(BarcodeFormat.CODE_39, "ABC*123").isValid)
        assertFalse(BarcodeValidator.validate(BarcodeFormat.CODE_39, "").isValid)
    }

    @Test
    fun `ITF requires even number of digits only`() {
        assertTrue(BarcodeValidator.validate(BarcodeFormat.ITF, "123456").isValid)
        assertTrue(BarcodeValidator.validate(BarcodeFormat.ITF, "00").isValid)
        assertFalse(BarcodeValidator.validate(BarcodeFormat.ITF, "12345").isValid)
        assertFalse(BarcodeValidator.validate(BarcodeFormat.ITF, "12A4").isValid)
        assertFalse(BarcodeValidator.validate(BarcodeFormat.ITF, "").isValid)
    }

    @Test
    fun `validate by string key returns null for unknown format`() {
        assertNull(BarcodeValidator.validate("QR_CODE", "hello"))
        assertTrue(BarcodeValidator.validate("ean_13", "4006381333931")!!.isValid)
    }

    @Test
    fun `GS1 check digit wraps modulo 10 to zero cleanly`() {
        // sum = (0+0+0+0+0+0)*1 + (0+0+0+0+0+0)*3 = 0 -> (10 - 0) % 10 = 0
        assertEquals(0, BarcodeValidator.calculateEan13CheckDigit("000000000000"))
        assertEquals(0, BarcodeValidator.calculateUpcACheckDigit("00000000000"))
        assertEquals(0, BarcodeValidator.calculateEan8CheckDigit("0000000"))
    }
}
