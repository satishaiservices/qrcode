package `in`.satishyadav.sanket.core

import com.google.zxing.common.BitMatrix
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Generates clean, infinitely scalable vector SVG XML strings for QR codes and 1D barcodes.
 *
 * Pure Kotlin core (`buildQrSvg`, `buildBarcodeSvg`) has zero Android dependencies for easy
 * JUnit 4 testing; suspend overloads execute on [Dispatchers.Default].
 */
object SvgExporter {

    /**
     * Generates a QR code SVG off the main thread.
     * Omits the background `<rect>` when [options.transparentBackground] is true.
     */
    suspend fun generateQrSvg(
        content: String,
        options: QrOptions = QrOptions()
    ): Result<String> = withContext(Dispatchers.Default) {
        CodeMatrixEncoder.encodeQrMatrix(content, options.errorCorrection)
            .map { matrix -> buildQrSvg(matrix, options) }
    }

    /**
     * Generates a 1D barcode SVG off the main thread (Book/Retail style `<text>` when enabled).
     * Omits the background `<rect>` when [options.transparentBackground] is true.
     */
    suspend fun generateBarcodeSvg(
        content: String,
        options: BarcodeOptions = BarcodeOptions()
    ): Result<String> = withContext(Dispatchers.Default) {
        CodeMatrixEncoder.encodeBarcodeMatrix(content, options.format)
            .map { encoded -> buildBarcodeSvg(encoded, options) }
    }

    /**
     * Renders a pure QR [BitMatrix] into a compact SVG document using a single merged `<path>`
     * with `shape-rendering="crispEdges"` to eliminate sub-pixel hairline gaps.
     */
    fun buildQrSvg(
        matrix: BitMatrix,
        options: QrOptions = QrOptions()
    ): String {
        val margin = options.clampedMargin
        val sizePx = options.clampedSizePx
        val totalModules = matrix.width + (margin * 2)
        val fgHex = argbToHexRgb(options.foregroundColor)

        val pathData = StringBuilder(matrix.width * matrix.height)
        for (y in 0 until matrix.height) {
            var x = 0
            while (x < matrix.width) {
                if (matrix.get(x, y)) {
                    val runStart = x
                    while (x < matrix.width && matrix.get(x, y)) {
                        x++
                    }
                    val runLength = x - runStart
                    pathData.append('M')
                        .append(runStart + margin)
                        .append(',')
                        .append(y + margin)
                        .append('h')
                        .append(runLength)
                        .append("v1h-")
                        .append(runLength)
                        .append('z')
                } else {
                    x++
                }
            }
        }

        return buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine(
                """<svg xmlns="http://www.w3.org/2000/svg" version="1.1" width="$sizePx" height="$sizePx" viewBox="0 0 $totalModules $totalModules" shape-rendering="crispEdges">"""
            )
            if (!options.transparentBackground) {
                val bgHex = argbToHexRgb(options.backgroundColor)
                appendLine("""  <rect width="$totalModules" height="$totalModules" fill="$bgHex"/>""")
            }
            if (pathData.isNotEmpty()) {
                appendLine("""  <path fill="$fgHex" d="$pathData"/>""")
            }
            append("</svg>")
        }
    }

    /**
     * Renders a 1D [CodeMatrixEncoder.EncodedBarcode] into a crisp vector SVG document with
     * optional Book/Retail-style `<text>` digits centered beneath the vertical bars.
     */
    fun buildBarcodeSvg(
        encoded: CodeMatrixEncoder.EncodedBarcode,
        options: BarcodeOptions = BarcodeOptions()
    ): String {
        val width = options.clampedWidthPx
        val height = options.clampedHeightPx
        val matrix = encoded.matrix
        val moduleCount = matrix.width
        val fgHex = argbToHexRgb(options.foregroundColor)

        val sidePadding = (width * options.clampedQuietZoneFraction)
        val topPadding = (height * 0.08f)
        val bottomPadding = (height * 0.06f)
        val drawableWidth = (width - sidePadding * 2f).coerceAtLeast(1f)
        val moduleWidth = drawableWidth / moduleCount

        val textAreaHeight = if (options.showHumanReadableText) {
            (height * 0.22f).coerceAtLeast(24f)
        } else {
            0f
        }
        val barHeight = (height - topPadding - bottomPadding - textAreaHeight).coerceAtLeast(16f)

        val pathData = StringBuilder(moduleCount * 8)
        var x = 0
        while (x < moduleCount) {
            if (matrix.get(x, 0)) {
                val runStart = x
                while (x < moduleCount && matrix.get(x, 0)) {
                    x++
                }
                val rectX = sidePadding + runStart * moduleWidth
                val rectW = (x - runStart) * moduleWidth
                pathData.append('M')
                    .append(formatNumber(rectX))
                    .append(',')
                    .append(formatNumber(topPadding))
                    .append('h')
                    .append(formatNumber(rectW))
                    .append('v')
                    .append(formatNumber(barHeight))
                    .append("h-")
                    .append(formatNumber(rectW))
                    .append('z')
            } else {
                x++
            }
        }

        return buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine(
                """<svg xmlns="http://www.w3.org/2000/svg" version="1.1" width="$width" height="$height" viewBox="0 0 $width $height">"""
            )
            if (!options.transparentBackground) {
                val bgHex = argbToHexRgb(options.backgroundColor)
                appendLine("""  <rect width="$width" height="$height" fill="$bgHex"/>""")
            }
            if (pathData.isNotEmpty()) {
                appendLine("""  <path fill="$fgHex" shape-rendering="crispEdges" d="$pathData"/>""")
            }
            if (options.showHumanReadableText) {
                val fontSize = (textAreaHeight * 0.72f).coerceIn(12f, width / 12f)
                val baselineY = topPadding + barHeight + textAreaHeight * 0.78f
                val escapedLabel = escapeXml(encoded.humanReadableLabel)
                appendLine(
                    """  <text x="${formatNumber(width / 2f)}" y="${formatNumber(baselineY)}" fill="$fgHex" font-family="monospace, sans-serif" font-size="${formatNumber(fontSize)}" text-anchor="middle" letter-spacing="1.2">$escapedLabel</text>"""
                )
            }
            append("</svg>")
        }
    }

    internal fun argbToHexRgb(color: Int): String =
        String.format(Locale.ROOT, "#%06X", color and 0x00FFFFFF)

    internal fun escapeXml(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private fun formatNumber(value: Float): String =
        String.format(Locale.ROOT, "%.2f", value).trimEnd('0').trimEnd('.')
}
