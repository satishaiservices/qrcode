package `in`.satishyadav.sanket.ui.scan

import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import `in`.satishyadav.sanket.data.HistoryEntry
import `in`.satishyadav.sanket.util.ParsedPayload
import `in`.satishyadav.sanket.util.PayloadParser

/**
 * Scanner mode controlled by the bottom `[ QR | Barcode ]` toggle.
 * Defaults to [QR].
 */
enum class ScanMode(val label: String) {
    QR("QR"),
    BARCODE("Barcode");

    companion object {
        val DEFAULT: ScanMode = QR
    }
}

/**
 * Decoded result emitted by live CameraX scanning or offline Gallery Photo Picker decoding.
 */
data class ScannedCode(
    val rawValue: String,
    val payload: ParsedPayload,
    val sourceFormatHint: String?,
    val fromGallery: Boolean = false
) {
    fun toHistoryEntry(): HistoryEntry = HistoryEntry(
        mode = payload.mode,
        direction = HistoryEntry.DIRECTION_SCANNED,
        format = payload.format,
        rawContent = payload.raw,
        timestamp = System.currentTimeMillis()
    )
}

object MlKitBarcodeConfig {

    /**
     * Scopes live ML Kit scanning strictly to the active [ScanMode] for maximum speed and
     * minimal CPU/battery usage.
     */
    fun scannerOptionsFor(mode: ScanMode): BarcodeScannerOptions = when (mode) {
        ScanMode.QR -> BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()

        ScanMode.BARCODE -> BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_ITF
            )
            .build()
    }

    /**
     * Gallery Photo Picker scanner accepts BOTH QR and all supported 1D Barcode formats.
     */
    fun galleryScannerOptions(): BarcodeScannerOptions =
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_ITF
            )
            .build()

    /** Maps an ML Kit format constant to Sanket's barcode format key (null for QR / other). */
    fun toBarcodeFormatHint(mlKitFormat: Int): String? = when (mlKitFormat) {
        Barcode.FORMAT_EAN_13 -> HistoryEntry.FORMAT_EAN_13
        Barcode.FORMAT_UPC_A -> HistoryEntry.FORMAT_UPC_A
        Barcode.FORMAT_EAN_8 -> HistoryEntry.FORMAT_EAN_8
        Barcode.FORMAT_CODE_128 -> HistoryEntry.FORMAT_CODE_128
        Barcode.FORMAT_CODE_39 -> HistoryEntry.FORMAT_CODE_39
        Barcode.FORMAT_ITF -> HistoryEntry.FORMAT_ITF
        else -> null
    }

    fun toScannedCode(barcode: Barcode, fromGallery: Boolean): ScannedCode? {
        val raw = barcode.rawValue?.takeIf { it.isNotBlank() } ?: return null
        val formatHint = toBarcodeFormatHint(barcode.format)
        val parsed = PayloadParser.parse(rawContent = raw, barcodeFormatHint = formatHint)
        return ScannedCode(
            rawValue = raw,
            payload = parsed,
            sourceFormatHint = formatHint,
            fromGallery = fromGallery
        )
    }
}
