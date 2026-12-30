package `in`.satishyadav.sanket.core

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.google.zxing.common.BitMatrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * High-performance offline QR Code and 1D Barcode bitmap generator running on [Dispatchers.Default].
 *
 * Design highlights:
 * - Pure QR codes (no center logo embedding).
 * - Memory-safe at up to 4096 px: QR rendering uses a single reusable row buffer (<= 16 KB)
 *   instead of allocating a second 64 MB full-frame `IntArray`; 1D barcodes draw merged dark runs.
 * - Explicit `OutOfMemoryError` protection returning a clean [Result.failure].
 */
object CodeGenerator {

    /**
     * Generates a pure QR Code [Bitmap] off the main thread.
     */
    suspend fun generateQrBitmap(
        content: String,
        options: QrOptions = QrOptions()
    ): Result<Bitmap> = withContext(Dispatchers.Default) {
        val matrixResult = CodeMatrixEncoder.encodeQrMatrix(content, options.errorCorrection)
        val matrix = matrixResult.getOrElse { return@withContext Result.failure(it) }
        renderQrBitmap(matrix, options)
    }

    /**
     * Generates a 1D Barcode [Bitmap] (with optional Book/Retail-style text below bars)
     * off the main thread.
     */
    suspend fun generateBarcodeBitmap(
        content: String,
        options: BarcodeOptions = BarcodeOptions()
    ): Result<Bitmap> = withContext(Dispatchers.Default) {
        val encodedResult = CodeMatrixEncoder.encodeBarcodeMatrix(content, options.format)
        val encoded = encodedResult.getOrElse { return@withContext Result.failure(it) }
        renderBarcodeBitmap(encoded, options)
    }

    private fun renderQrBitmap(matrix: BitMatrix, options: QrOptions): Result<Bitmap> {
        val size = options.clampedSizePx
        val margin = options.clampedMargin
        val fgColor = options.foregroundColor
        val bgColor = if (options.transparentBackground) Color.TRANSPARENT else options.backgroundColor
        val totalModules = matrix.width + (margin * 2)

        var bitmap: Bitmap? = null
        return try {
            val outBitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            bitmap = outBitmap
            outBitmap.setHasAlpha(options.transparentBackground || Color.alpha(bgColor) < 255 || Color.alpha(fgColor) < 255)

            // Single-row buffer avoids allocating a second 64 MB IntArray at 4096 x 4096 px.
            val rowPixels = IntArray(size)

            if (totalModules <= size) {
                // Crisp integer module scaling centered cleanly within the canvas.
                val scale = size / totalModules
                val contentPx = totalModules * scale
                val offset = (size - contentPx) / 2

                // Fill top/bottom border rows once.
                rowPixels.fill(bgColor)
                for (y in 0 until offset) {
                    outBitmap.setPixels(rowPixels, 0, size, 0, y, size, 1)
                }
                for (y in (offset + contentPx) until size) {
                    outBitmap.setPixels(rowPixels, 0, size, 0, y, size, 1)
                }

                // Render each QR module row once, then stamp it `scale` times vertically.
                for (modY in 0 until totalModules) {
                    val matrixY = modY - margin
                    rowPixels.fill(bgColor)
                    if (matrixY in 0 until matrix.height) {
                        for (modX in 0 until matrix.width) {
                            if (matrix.get(modX, matrixY)) {
                                val startX = offset + (modX + margin) * scale
                                val endX = startX + scale
                                rowPixels.fill(fgColor, startX, endX)
                            }
                        }
                    }
                    val baseY = offset + modY * scale
                    for (dy in 0 until scale) {
                        outBitmap.setPixels(rowPixels, 0, size, 0, baseY + dy, size, 1)
                    }
                }
            } else {
                // Nearest-neighbor fallback for extremely dense Version-40 QR codes at 256 px.
                for (y in 0 until size) {
                    val modY = (y * totalModules) / size - margin
                    rowPixels.fill(bgColor)
                    if (modY in 0 until matrix.height) {
                        for (x in 0 until size) {
                            val modX = (x * totalModules) / size - margin
                            if (modX in 0 until matrix.width && matrix.get(modX, modY)) {
                                rowPixels[x] = fgColor
                            }
                        }
                    }
                    outBitmap.setPixels(rowPixels, 0, size, 0, y, size, 1)
                }
            }

            Result.success(outBitmap)
        } catch (_: OutOfMemoryError) {
            bitmap?.recycle()
            Result.failure(
                IllegalStateException(
                    "Not enough memory to render ${size}×${size} px QR code. Try a smaller resolution."
                )
            )
        }
    }

    private fun renderBarcodeBitmap(
        encoded: CodeMatrixEncoder.EncodedBarcode,
        options: BarcodeOptions
    ): Result<Bitmap> {
        val width = options.clampedWidthPx
        val height = options.clampedHeightPx
        val matrix = encoded.matrix
        val moduleCount = matrix.width
        val fgColor = options.foregroundColor
        val bgColor = if (options.transparentBackground) Color.TRANSPARENT else options.backgroundColor

        var bitmap: Bitmap? = null
        return try {
            val outBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap = outBitmap
            outBitmap.setHasAlpha(options.transparentBackground || Color.alpha(bgColor) < 255 || Color.alpha(fgColor) < 255)

            val canvas = Canvas(outBitmap)
            if (!options.transparentBackground) {
                canvas.drawColor(bgColor)
            }

            val sidePadding = width * options.clampedQuietZoneFraction
            val topPadding = height * 0.08f
            val bottomPadding = height * 0.06f
            val drawableWidth = (width - sidePadding * 2f).coerceAtLeast(1f)
            val moduleWidth = drawableWidth / moduleCount

            val textAreaHeight = if (options.showHumanReadableText) {
                (height * 0.22f).coerceAtLeast(24f)
            } else {
                0f
            }
            val barBottom = (height - bottomPadding - textAreaHeight).coerceAtLeast(topPadding + 16f)

            // Crisp un-aliased rectangles for merged horizontal runs of dark bars.
            val barPaint = Paint().apply {
                color = fgColor
                style = Paint.Style.FILL
                isAntiAlias = false
            }

            var x = 0
            while (x < moduleCount) {
                if (matrix.get(x, 0)) {
                    val runStart = x
                    while (x < moduleCount && matrix.get(x, 0)) {
                        x++
                    }
                    val left = sidePadding + runStart * moduleWidth
                    val right = sidePadding + x * moduleWidth
                    canvas.drawRect(left, topPadding, right, barBottom, barPaint)
                } else {
                    x++
                }
            }

            if (options.showHumanReadableText) {
                val label = encoded.humanReadableLabel
                val maxTextWidth = (width - sidePadding * 1.2f).coerceAtLeast(width * 0.7f)
                var textSize = (textAreaHeight * 0.72f).coerceIn(12f, width / 12f)

                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = fgColor
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.MONOSPACE
                    letterSpacing = 0.08f
                    this.textSize = textSize
                }

                // Shrink font proportionally if a long Code 128 label would exceed barcode width.
                val measured = textPaint.measureText(label)
                if (measured > maxTextWidth && measured > 0f) {
                    textSize = (textSize * (maxTextWidth / measured)).coerceAtLeast(10f)
                    textPaint.textSize = textSize
                }

                val fontMetrics = textPaint.fontMetrics
                val centerY = barBottom + textAreaHeight / 2f
                val baselineY = centerY - (fontMetrics.ascent + fontMetrics.descent) / 2f
                canvas.drawText(label, width / 2f, baselineY, textPaint)
            }

            Result.success(outBitmap)
        } catch (_: OutOfMemoryError) {
            bitmap?.recycle()
            Result.failure(
                IllegalStateException(
                    "Not enough memory to render ${width}×${height} px barcode. Try a smaller resolution."
                )
            )
        }
    }

    /**
     * Composites a potentially transparent [source] bitmap onto an opaque [solidColor] background.
     * Always allocates a new bitmap; caller is responsible for recycling it when done.
     */
    internal fun flattenToSolidBackground(source: Bitmap, solidColor: Int): Result<Bitmap> {
        val opaqueColor = solidColor or 0xFF000000.toInt()
        var flattened: Bitmap? = null
        return try {
            val outBitmap = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            flattened = outBitmap
            val canvas = Canvas(outBitmap)
            canvas.drawColor(opaqueColor)
            canvas.drawBitmap(source, 0f, 0f, null)
            Result.success(outBitmap)
        } catch (_: OutOfMemoryError) {
            flattened?.recycle()
            Result.failure(
                IllegalStateException("Not enough memory to flatten image for JPEG export.")
            )
        }
    }
}
