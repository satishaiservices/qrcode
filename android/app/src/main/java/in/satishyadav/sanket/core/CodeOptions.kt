package `in`.satishyadav.sanket.core

import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import `in`.satishyadav.sanket.util.BarcodeValidator

/**
 * Supported QR error correction levels (default [M]).
 */
enum class QrErrorCorrection(
    val zxingLevel: ErrorCorrectionLevel,
    val label: String,
    val recoveryPercent: String
) {
    L(ErrorCorrectionLevel.L, "L", "~7%"),
    M(ErrorCorrectionLevel.M, "M", "~15%"),
    Q(ErrorCorrectionLevel.Q, "Q", "~25%"),
    H(ErrorCorrectionLevel.H, "H", "~30%");

    companion object {
        val DEFAULT: QrErrorCorrection = M
    }
}

/**
 * Configuration for generating pure QR codes (no center logo).
 */
data class QrOptions(
    val errorCorrection: QrErrorCorrection = QrErrorCorrection.DEFAULT,
    /** Quiet-zone margin in modules on each side (default 4). */
    val quietZoneMargin: Int = DEFAULT_QUIET_ZONE,
    /** Output square pixel dimension (256..4096, default 512). */
    val sizePx: Int = DEFAULT_SIZE_PX,
    /** Foreground ARGB color (default `#000000`). */
    val foregroundColor: Int = DEFAULT_FOREGROUND_COLOR,
    /** Background ARGB color (default `#FFFFFF`). Ignored when [transparentBackground] is true. */
    val backgroundColor: Int = DEFAULT_BACKGROUND_COLOR,
    /** When true, renders with alpha = 0 background (SVG omits background `<rect>`). */
    val transparentBackground: Boolean = false
) {
    val clampedSizePx: Int get() = sizePx.coerceIn(MIN_SIZE_PX, MAX_SIZE_PX)
    val clampedMargin: Int get() = quietZoneMargin.coerceIn(MIN_QUIET_ZONE, MAX_QUIET_ZONE)

    companion object {
        const val MIN_SIZE_PX = 256
        const val DEFAULT_SIZE_PX = 512
        const val MAX_SIZE_PX = 4096

        const val MIN_QUIET_ZONE = 0
        const val DEFAULT_QUIET_ZONE = 4
        const val MAX_QUIET_ZONE = 16

        const val DEFAULT_FOREGROUND_COLOR: Int = 0xFF000000.toInt()
        const val DEFAULT_BACKGROUND_COLOR: Int = 0xFFFFFFFF.toInt()
    }
}

/**
 * Configuration for generating 1D barcodes with optional Book/Retail-style text below bars.
 */
data class BarcodeOptions(
    val format: BarcodeValidator.BarcodeFormat = BarcodeValidator.BarcodeFormat.CODE_128,
    /** Output width in pixels (256..4096, default 800). */
    val widthPx: Int = DEFAULT_WIDTH_PX,
    /** Output height in pixels (120..2048, default 320). */
    val heightPx: Int = DEFAULT_HEIGHT_PX,
    /** Horizontal quiet-zone padding ratio relative to bar width (default 0.06 = 6% each side). */
    val quietZoneFraction: Float = DEFAULT_QUIET_ZONE_FRACTION,
    /** Book/Retail style: human-readable digits/text centered below bars (default true). */
    val showHumanReadableText: Boolean = true,
    /** Foreground ARGB color (default `#000000`). */
    val foregroundColor: Int = QrOptions.DEFAULT_FOREGROUND_COLOR,
    /** Background ARGB color (default `#FFFFFF`). Ignored when [transparentBackground] is true. */
    val backgroundColor: Int = QrOptions.DEFAULT_BACKGROUND_COLOR,
    /** When true, renders with alpha = 0 background (SVG omits background `<rect>`). */
    val transparentBackground: Boolean = false
) {
    val clampedWidthPx: Int get() = widthPx.coerceIn(MIN_WIDTH_PX, MAX_WIDTH_PX)
    val clampedHeightPx: Int get() = heightPx.coerceIn(MIN_HEIGHT_PX, MAX_HEIGHT_PX)
    val clampedQuietZoneFraction: Float get() = quietZoneFraction.coerceIn(0f, 0.2f)

    companion object {
        const val MIN_WIDTH_PX = 256
        const val DEFAULT_WIDTH_PX = 800
        const val MAX_WIDTH_PX = 4096

        const val MIN_HEIGHT_PX = 120
        const val DEFAULT_HEIGHT_PX = 320
        const val MAX_HEIGHT_PX = 2048

        const val DEFAULT_QUIET_ZONE_FRACTION = 0.06f
    }
}

/**
 * Supported offline export file formats.
 */
enum class ExportFormat(
    val extension: String,
    val mimeType: String,
    val displayName: String,
    val supportsTransparency: Boolean
) {
    PNG(extension = "png", mimeType = "image/png", displayName = "PNG", supportsTransparency = true),
    SVG(extension = "svg", mimeType = "image/svg+xml", displayName = "SVG", supportsTransparency = true),
    JPEG(extension = "jpg", mimeType = "image/jpeg", displayName = "JPEG", supportsTransparency = false);

    companion object {
        val DEFAULT: ExportFormat = PNG
    }
}
