package `in`.satishyadav.sanket.core

import com.google.zxing.BarcodeFormat as ZxingBarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import `in`.satishyadav.sanket.util.BarcodeValidator
import `in`.satishyadav.sanket.util.BarcodeValidator.BarcodeFormat

/**
 * Pure-Kotlin ZXing matrix encoder shared by [CodeGenerator] (Bitmap) and [SvgExporter] (SVG).
 * Keeps encoding, quiet-zone handling, barcode validation, and retail label formatting identical
 * across raster and vector outputs with zero Android dependencies.
 */
object CodeMatrixEncoder {

    data class EncodedBarcode(
        val matrix: BitMatrix,
        val format: BarcodeFormat,
        val normalizedContent: String,
        val humanReadableLabel: String
    )

    /**
     * Encodes a pure QR code matrix with zero embedded margin (quiet zone is applied explicitly
     * by the renderer for mathematically exact module alignment).
     */
    fun encodeQrMatrix(
        content: String,
        errorCorrection: QrErrorCorrection = QrErrorCorrection.DEFAULT
    ): Result<BitMatrix> {
        if (content.isEmpty()) {
            return Result.failure(IllegalArgumentException("QR content cannot be empty."))
        }
        return try {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to errorCorrection.zxingLevel,
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 0
            )
            val matrix = QRCodeWriter().encode(
                content,
                ZxingBarcodeFormat.QR_CODE,
                0,
                0,
                hints
            )
            Result.success(matrix)
        } catch (exception: WriterException) {
            Result.failure(
                IllegalArgumentException(exception.message ?: "Failed to encode QR code.", exception)
            )
        } catch (exception: IllegalArgumentException) {
            Result.failure(exception)
        }
    }

    /**
     * Validates [content] via [BarcodeValidator] (auto-calculating GS1 check digits when omitted)
     * and encodes a crisp 1D barcode [BitMatrix] with zero embedded margin.
     */
    fun encodeBarcodeMatrix(
        content: String,
        format: BarcodeFormat
    ): Result<EncodedBarcode> {
        val validation = BarcodeValidator.validate(format, content)
        if (!validation.isValid) {
            return Result.failure(
                IllegalArgumentException(validation.errorMessage ?: "Invalid ${format.displayName} value.")
            )
        }

        val zxingFormat = format.toZxingFormat()
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 0
            )
            val matrix = MultiFormatWriter().encode(
                validation.normalizedContent,
                zxingFormat,
                0,
                1,
                hints
            )
            Result.success(
                EncodedBarcode(
                    matrix = matrix,
                    format = format,
                    normalizedContent = validation.normalizedContent,
                    humanReadableLabel = formatHumanReadableLabel(format, validation.normalizedContent)
                )
            )
        } catch (exception: WriterException) {
            Result.failure(
                IllegalArgumentException(
                    exception.message ?: "Failed to encode ${format.displayName} barcode.",
                    exception
                )
            )
        } catch (exception: IllegalArgumentException) {
            Result.failure(exception)
        }
    }

    /**
     * Formats Book/Retail-style grouped labels for GS1 barcodes and returns raw text otherwise.
     */
    fun formatHumanReadableLabel(format: BarcodeFormat, normalizedContent: String): String =
        when (format) {
            BarcodeFormat.EAN_13 -> if (normalizedContent.length == 13) {
                "${normalizedContent[0]}  ${normalizedContent.substring(1, 7)}  ${normalizedContent.substring(7, 13)}"
            } else {
                normalizedContent
            }

            BarcodeFormat.UPC_A -> if (normalizedContent.length == 12) {
                "${normalizedContent[0]}  ${normalizedContent.substring(1, 6)}  ${normalizedContent.substring(6, 11)}  ${normalizedContent[11]}"
            } else {
                normalizedContent
            }

            BarcodeFormat.EAN_8 -> if (normalizedContent.length == 8) {
                "${normalizedContent.substring(0, 4)}  ${normalizedContent.substring(4, 8)}"
            } else {
                normalizedContent
            }

            BarcodeFormat.CODE_128,
            BarcodeFormat.CODE_39,
            BarcodeFormat.ITF -> normalizedContent
        }

    private fun BarcodeFormat.toZxingFormat(): ZxingBarcodeFormat = when (this) {
        BarcodeFormat.EAN_13 -> ZxingBarcodeFormat.EAN_13
        BarcodeFormat.UPC_A -> ZxingBarcodeFormat.UPC_A
        BarcodeFormat.EAN_8 -> ZxingBarcodeFormat.EAN_8
        BarcodeFormat.CODE_128 -> ZxingBarcodeFormat.CODE_128
        BarcodeFormat.CODE_39 -> ZxingBarcodeFormat.CODE_39
        BarcodeFormat.ITF -> ZxingBarcodeFormat.ITF
    }
}
