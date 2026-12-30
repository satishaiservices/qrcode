package `in`.satishyadav.sanket.core

import `in`.satishyadav.sanket.util.BarcodeValidator.BarcodeFormat
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.xml.sax.InputSource

class SvgExporterTest {

    @Test
    fun `QR SVG includes solid rect by default and omits rect when transparent`() {
        val matrix = CodeMatrixEncoder.encodeQrMatrix("Sanket", QrErrorCorrection.Q).getOrThrow()

        val solidSvg = SvgExporter.buildQrSvg(
            matrix = matrix,
            options = QrOptions(
                sizePx = 512,
                quietZoneMargin = 4,
                foregroundColor = 0xFF6F4E37.toInt(),
                backgroundColor = 0xFFF8F3ED.toInt(),
                transparentBackground = false
            )
        )
        assertTrue(solidSvg.startsWith("<?xml"))
        assertTrue(solidSvg.contains("""width="512" height="512""""))
        assertTrue(solidSvg.contains("""<rect width="""))
        assertTrue(solidSvg.contains("""fill="#F8F3ED""""))
        assertTrue(solidSvg.contains("""fill="#6F4E37""""))
        assertTrue(solidSvg.contains("""shape-rendering="crispEdges""""))

        val transparentSvg = SvgExporter.buildQrSvg(
            matrix = matrix,
            options = QrOptions(transparentBackground = true)
        )
        assertFalse(transparentSvg.contains("<rect "))
        assertTrue(transparentSvg.contains("<path "))
    }

    @Test
    fun `Barcode SVG renders book-style text toggle and respects transparent background`() {
        val encoded = CodeMatrixEncoder.encodeBarcodeMatrix("400638133393", BarcodeFormat.EAN_13)
            .getOrThrow()

        val withText = SvgExporter.buildBarcodeSvg(
            encoded = encoded,
            options = BarcodeOptions(
                format = BarcodeFormat.EAN_13,
                widthPx = 800,
                heightPx = 320,
                showHumanReadableText = true,
                transparentBackground = false
            )
        )
        assertTrue(withText.contains("<rect "))
        assertTrue(withText.contains("<text "))
        assertTrue(withText.contains("4  006381  333931"))

        val noTextTransparent = SvgExporter.buildBarcodeSvg(
            encoded = encoded,
            options = BarcodeOptions(
                format = BarcodeFormat.EAN_13,
                showHumanReadableText = false,
                transparentBackground = true
            )
        )
        assertFalse(noTextTransparent.contains("<rect "))
        assertFalse(noTextTransparent.contains("<text "))
    }

    @Test
    fun `emitted QR and Barcode SVGs parse as valid XML documents`() {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        val qrMatrix = CodeMatrixEncoder.encodeQrMatrix("https://satishyadav.in").getOrThrow()
        val qrSvg = SvgExporter.buildQrSvg(qrMatrix, QrOptions(transparentBackground = true))
        val qrDoc = factory.newDocumentBuilder().parse(InputSource(StringReader(qrSvg)))
        assertEquals("svg", qrDoc.documentElement.localName)

        val barcode = CodeMatrixEncoder.encodeBarcodeMatrix("A&B<C>", BarcodeFormat.CODE_128).getOrThrow()
        val barcodeSvg = SvgExporter.buildBarcodeSvg(
            barcode,
            BarcodeOptions(format = BarcodeFormat.CODE_128, showHumanReadableText = true)
        )
        val barcodeDoc = factory.newDocumentBuilder().parse(InputSource(StringReader(barcodeSvg)))
        assertEquals("svg", barcodeDoc.documentElement.localName)
    }

    @Test
    fun `escapeXml escapes special XML characters for Code 128 labels`() {
        assertEquals("A&amp;B&lt;C&gt;&quot;D&apos;", SvgExporter.escapeXml("A&B<C>\"D'"))
    }
}
