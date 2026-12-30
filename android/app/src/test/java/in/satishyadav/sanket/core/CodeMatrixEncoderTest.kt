package `in`.satishyadav.sanket.core

import `in`.satishyadav.sanket.util.BarcodeValidator.BarcodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeMatrixEncoderTest {

    @Test
    fun `encodes pure QR matrix and rejects empty input`() {
        val ok = CodeMatrixEncoder.encodeQrMatrix("https://satishyadav.in", QrErrorCorrection.M)
        assertTrue(ok.isSuccess)
        val matrix = ok.getOrThrow()
        assertTrue(matrix.width >= 21)
        assertEquals(matrix.width, matrix.height)

        assertTrue(CodeMatrixEncoder.encodeQrMatrix("").isFailure)
    }

    @Test
    fun `encodes all supported 1D barcode formats and auto-calculates check digits`() {
        val ean13 = CodeMatrixEncoder.encodeBarcodeMatrix("400638133393", BarcodeFormat.EAN_13)
        assertTrue(ean13.isSuccess)
        assertEquals("4006381333931", ean13.getOrThrow().normalizedContent)
        assertEquals("4  006381  333931", ean13.getOrThrow().humanReadableLabel)

        val upcA = CodeMatrixEncoder.encodeBarcodeMatrix("03600029145", BarcodeFormat.UPC_A)
        assertTrue(upcA.isSuccess)
        assertEquals("036000291452", upcA.getOrThrow().normalizedContent)

        val ean8 = CodeMatrixEncoder.encodeBarcodeMatrix("9638507", BarcodeFormat.EAN_8)
        assertTrue(ean8.isSuccess)
        assertEquals("96385074", ean8.getOrThrow().normalizedContent)
        assertEquals("9638  5074", ean8.getOrThrow().humanReadableLabel)

        assertTrue(CodeMatrixEncoder.encodeBarcodeMatrix("Sanket-128", BarcodeFormat.CODE_128).isSuccess)
        assertTrue(CodeMatrixEncoder.encodeBarcodeMatrix("CODE-39", BarcodeFormat.CODE_39).isSuccess)
        assertTrue(CodeMatrixEncoder.encodeBarcodeMatrix("123456", BarcodeFormat.ITF).isSuccess)

        // Invalid inputs fail cleanly
        assertFalse(CodeMatrixEncoder.encodeBarcodeMatrix("12345", BarcodeFormat.ITF).isSuccess)
        assertFalse(CodeMatrixEncoder.encodeBarcodeMatrix("lower", BarcodeFormat.CODE_39).isSuccess)
    }
}
