package `in`.satishyadav.sanket.core

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Exports generated QR codes and 1D barcodes offline via MediaStore (`Pictures/Sanket`)
 * or Share Cache [FileProvider] — zero legacy broad storage permissions required.
 *
 * All disk and compression work runs on [Dispatchers.IO].
 */
object MediaExporter {

    private const val MEDIA_FOLDER_NAME = "Sanket"
    private const val SHARE_CACHE_DIR = "shared_codes"
    private const val STALE_CACHE_AGE_MS = 24L * 60L * 60L * 1000L
    private const val JPEG_QUALITY = 92

    data class ExportOutput(
        val uri: Uri,
        val fileName: String,
        val format: ExportFormat,
        val savedLocation: String
    )

    /**
     * Saves a QR code to device storage via MediaStore in PNG (default), SVG, or JPEG format.
     *
     * - PNG: preserves transparency when [options.transparentBackground] is true.
     * - SVG: infinite vector XML with no background `<rect>` when [options.transparentBackground]
     *   is true (note: defaults to transparent vector unless overridden).
     * - JPEG: always flattened onto a solid background so transparent areas never turn black.
     */
    suspend fun saveQrToGallery(
        context: Context,
        content: String,
        format: ExportFormat = ExportFormat.DEFAULT,
        options: QrOptions = QrOptions(),
        fileBaseName: String = "sanket_qr_${System.currentTimeMillis()}"
    ): Result<ExportOutput> {
        val fileName = sanitizeFileBaseName(fileBaseName) + ".${format.extension}"
        return when (format) {
            ExportFormat.SVG -> {
                val svgOptions = options.copy(transparentBackground = true)
                val svg = SvgExporter.generateQrSvg(content, svgOptions)
                    .getOrElse { return Result.failure(it) }
                writeSvgToMediaStore(context, svg, fileName)
            }

            ExportFormat.PNG -> {
                val bitmap = CodeGenerator.generateQrBitmap(content, options)
                    .getOrElse { return Result.failure(it) }
                try {
                    writeBitmapToMediaStore(context, bitmap, format, fileName, options.backgroundColor)
                } finally {
                    bitmap.recycle()
                }
            }

            ExportFormat.JPEG -> {
                val solidOptions = options.copy(transparentBackground = false)
                val bitmap = CodeGenerator.generateQrBitmap(content, solidOptions)
                    .getOrElse { return Result.failure(it) }
                try {
                    writeBitmapToMediaStore(context, bitmap, format, fileName, solidOptions.backgroundColor)
                } finally {
                    bitmap.recycle()
                }
            }
        }
    }

    /**
     * Saves a 1D barcode to device storage via MediaStore in PNG (default), SVG, or JPEG format.
     */
    suspend fun saveBarcodeToGallery(
        context: Context,
        content: String,
        format: ExportFormat = ExportFormat.DEFAULT,
        options: BarcodeOptions = BarcodeOptions(),
        fileBaseName: String = "sanket_${options.format.formatKey.lowercase(Locale.ROOT)}_${System.currentTimeMillis()}"
    ): Result<ExportOutput> {
        val fileName = sanitizeFileBaseName(fileBaseName) + ".${format.extension}"
        return when (format) {
            ExportFormat.SVG -> {
                val svgOptions = options.copy(transparentBackground = true)
                val svg = SvgExporter.generateBarcodeSvg(content, svgOptions)
                    .getOrElse { return Result.failure(it) }
                writeSvgToMediaStore(context, svg, fileName)
            }

            ExportFormat.PNG -> {
                val bitmap = CodeGenerator.generateBarcodeBitmap(content, options)
                    .getOrElse { return Result.failure(it) }
                try {
                    writeBitmapToMediaStore(context, bitmap, format, fileName, options.backgroundColor)
                } finally {
                    bitmap.recycle()
                }
            }

            ExportFormat.JPEG -> {
                val solidOptions = options.copy(transparentBackground = false)
                val bitmap = CodeGenerator.generateBarcodeBitmap(content, solidOptions)
                    .getOrElse { return Result.failure(it) }
                try {
                    writeBitmapToMediaStore(context, bitmap, format, fileName, solidOptions.backgroundColor)
                } finally {
                    bitmap.recycle()
                }
            }
        }
    }

    /**
     * Exports an already-rendered [Bitmap] directly to MediaStore (`Pictures/Sanket`).
     * Does NOT recycle the caller's [bitmap].
     */
    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        format: ExportFormat = ExportFormat.PNG,
        solidBackgroundFallback: Int = Color.WHITE,
        fileBaseName: String = "sanket_code_${System.currentTimeMillis()}"
    ): Result<ExportOutput> {
        if (format == ExportFormat.SVG) {
            return Result.failure(
                IllegalArgumentException("Use saveQrToGallery / saveBarcodeToGallery for vector SVG exports.")
            )
        }
        val fileName = sanitizeFileBaseName(fileBaseName) + ".${format.extension}"
        return writeBitmapToMediaStore(context, bitmap, format, fileName, solidBackgroundFallback)
    }

    /**
     * Writes an SVG XML string to `cacheDir/shared_codes/` and returns a [FileProvider] URI
     * suitable for Android Share Sheets.
     */
    suspend fun prepareSvgShareUri(
        context: Context,
        svgXml: String,
        fileBaseName: String = "sanket_code_${System.currentTimeMillis()}"
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        val fileName = sanitizeFileBaseName(fileBaseName) + ".${ExportFormat.SVG.extension}"
        try {
            val file = prepareShareFile(context, fileName)
            FileOutputStream(file).use { out ->
                out.write(svgXml.toByteArray(StandardCharsets.UTF_8))
                out.flush()
            }
            val uri = FileProvider.getUriForFile(context, fileProviderAuthority(context), file)
            Result.success(
                ExportOutput(
                    uri = uri,
                    fileName = fileName,
                    format = ExportFormat.SVG,
                    savedLocation = "Share cache"
                )
            )
        } catch (exception: IOException) {
            Result.failure(exception)
        } catch (exception: IllegalArgumentException) {
            Result.failure(exception)
        }
    }

    /**
     * Writes a [Bitmap] as PNG or JPEG to `cacheDir/shared_codes/` and returns a [FileProvider] URI
     * suitable for Android Share Sheets. Does NOT recycle the caller's [bitmap].
     */
    suspend fun prepareBitmapShareUri(
        context: Context,
        bitmap: Bitmap,
        format: ExportFormat = ExportFormat.PNG,
        solidBackgroundFallback: Int = Color.WHITE,
        fileBaseName: String = "sanket_code_${System.currentTimeMillis()}"
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        if (format == ExportFormat.SVG) {
            return@withContext Result.failure(
                IllegalArgumentException("Use prepareSvgShareUri for SVG sharing.")
            )
        }
        val fileName = sanitizeFileBaseName(fileBaseName) + ".${format.extension}"
        try {
            val file = prepareShareFile(context, fileName)
            val result = FileOutputStream(file).use { out ->
                compressBitmapToStream(bitmap, format, solidBackgroundFallback, out)
            }
            result.getOrElse {
                file.delete()
                return@withContext Result.failure(it)
            }
            val uri = FileProvider.getUriForFile(context, fileProviderAuthority(context), file)
            Result.success(
                ExportOutput(
                    uri = uri,
                    fileName = fileName,
                    format = format,
                    savedLocation = "Share cache"
                )
            )
        } catch (exception: IOException) {
            Result.failure(exception)
        } catch (exception: IllegalArgumentException) {
            Result.failure(exception)
        }
    }

    /** Builds a ready-to-launch share Intent with temporary read permission granted. */
    fun createShareIntent(output: ExportOutput, title: String = "Share code"): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = output.format.mimeType
            putExtra(Intent.EXTRA_STREAM, output.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, title)
    }

    private suspend fun writeBitmapToMediaStore(
        context: Context,
        bitmap: Bitmap,
        format: ExportFormat,
        fileName: String,
        solidBackgroundFallback: Int
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        val relativePath = "${Environment.DIRECTORY_PICTURES}/$MEDIA_FOLDER_NAME"
        writeToMediaStore(
            context = context,
            collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            relativePath = relativePath,
            fileName = fileName,
            mimeType = format.mimeType,
            format = format
        ) { outputStream ->
            compressBitmapToStream(bitmap, format, solidBackgroundFallback, outputStream)
        }
    }

    private suspend fun writeSvgToMediaStore(
        context: Context,
        svgXml: String,
        fileName: String
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        val svgBytes = svgXml.toByteArray(StandardCharsets.UTF_8)
        val picturesPath = "${Environment.DIRECTORY_PICTURES}/$MEDIA_FOLDER_NAME"

        val primaryResult = writeToMediaStore(
            context = context,
            collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            relativePath = picturesPath,
            fileName = fileName,
            mimeType = ExportFormat.SVG.mimeType,
            format = ExportFormat.SVG
        ) { outputStream ->
            try {
                outputStream.write(svgBytes)
                outputStream.flush()
                Result.success(Unit)
            } catch (exception: IOException) {
                Result.failure(exception)
            }
        }

        if (primaryResult.isSuccess) {
            return@withContext primaryResult
        }

        // Fallback for devices whose MediaStore Images table rejects image/svg+xml.
        val downloadsPath = "${Environment.DIRECTORY_DOWNLOADS}/$MEDIA_FOLDER_NAME"
        writeToMediaStore(
            context = context,
            collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            relativePath = downloadsPath,
            fileName = fileName,
            mimeType = ExportFormat.SVG.mimeType,
            format = ExportFormat.SVG
        ) { outputStream ->
            try {
                outputStream.write(svgBytes)
                outputStream.flush()
                Result.success(Unit)
            } catch (exception: IOException) {
                Result.failure(exception)
            }
        }
    }

    private fun writeToMediaStore(
        context: Context,
        collection: Uri,
        relativePath: String,
        fileName: String,
        mimeType: String,
        format: ExportFormat,
        writer: (OutputStream) -> Result<Unit>
    ): Result<ExportOutput> {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val itemUri = try {
            resolver.insert(collection, values)
        } catch (exception: IllegalArgumentException) {
            return Result.failure(exception)
        } ?: return Result.failure(IOException("Failed to create MediaStore entry for $fileName."))

        return try {
            val stream = resolver.openOutputStream(itemUri)
                ?: throw IOException("Failed to open output stream for $fileName.")
            stream.use { outputStream ->
                writer(outputStream).getOrElse { throw it }
            }

            val publishValues = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(itemUri, publishValues, null, null)

            Result.success(
                ExportOutput(
                    uri = itemUri,
                    fileName = fileName,
                    format = format,
                    savedLocation = relativePath
                )
            )
        } catch (exception: Exception) {
            resolver.delete(itemUri, null, null)
            Result.failure(exception)
        }
    }

    private fun compressBitmapToStream(
        bitmap: Bitmap,
        format: ExportFormat,
        solidBackgroundFallback: Int,
        outputStream: OutputStream
    ): Result<Unit> {
        return when (format) {
            ExportFormat.PNG -> {
                val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
                if (ok) Result.success(Unit)
                else Result.failure(IOException("Failed to compress PNG image."))
            }

            ExportFormat.JPEG -> {
                val toCompress = if (bitmap.hasAlpha()) {
                    CodeGenerator.flattenToSolidBackground(bitmap, solidBackgroundFallback)
                        .getOrElse { return Result.failure(it) }
                } else {
                    bitmap
                }
                try {
                    val ok = toCompress.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream)
                    if (ok) Result.success(Unit)
                    else Result.failure(IOException("Failed to compress JPEG image."))
                } finally {
                    if (toCompress !== bitmap) {
                        toCompress.recycle()
                    }
                }
            }

            ExportFormat.SVG -> Result.failure(
                IllegalArgumentException("SVG cannot be compressed from a Bitmap.")
            )
        }
    }

    private fun prepareShareFile(context: Context, fileName: String): File {
        val dir = File(context.cacheDir, SHARE_CACHE_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        cleanupStaleCacheFiles(dir)
        return File(dir, fileName)
    }

    private fun cleanupStaleCacheFiles(dir: File) {
        val cutoff = System.currentTimeMillis() - STALE_CACHE_AGE_MS
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                file.delete()
            }
        }
    }

    private fun fileProviderAuthority(context: Context): String =
        "${context.packageName}.fileprovider"

    private fun sanitizeFileBaseName(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .trim('_')
            .ifBlank { "sanket_code" }
}
