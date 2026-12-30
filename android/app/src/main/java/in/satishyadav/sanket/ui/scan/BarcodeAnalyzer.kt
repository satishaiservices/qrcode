package `in`.satishyadav.sanket.ui.scan

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Ultra-low-battery CameraX [ImageAnalysis.Analyzer] powered by bundled offline ML Kit.
 *
 * Optimizations:
 * - Minimum [MIN_FRAME_INTERVAL_MS] (120 ms, ~8 FPS) cooldown between processed frames.
 * - Drops frames immediately when paused or while a previous frame is still being analyzed.
 * - Always closes [ImageProxy] inside `addOnCompleteListener` to prevent memory/buffer leaks.
 */
class BarcodeAnalyzer(
    initialMode: ScanMode,
    private val isPaused: () -> Boolean,
    private val onCodeDetected: (ScannedCode) -> Unit
) : ImageAnalysis.Analyzer {

    private val isProcessing = AtomicBoolean(false)
    @Volatile
    private var lastAnalyzedTimeMs: Long = 0L

    private val scannerLock = Any()
    private var scanner: BarcodeScanner =
        BarcodeScanning.getClient(MlKitBarcodeConfig.scannerOptionsFor(initialMode))
    private var currentMode: ScanMode = initialMode
    private var isClosed: Boolean = false

    fun updateScanMode(newMode: ScanMode) {
        synchronized(scannerLock) {
            if (isClosed || currentMode == newMode) return
            scanner.close()
            scanner = BarcodeScanning.getClient(MlKitBarcodeConfig.scannerOptionsFor(newMode))
            currentMode = newMode
        }
    }

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        if (isPaused()) {
            imageProxy.close()
            return
        }

        val nowMs = SystemClock.elapsedRealtime()
        if (nowMs - lastAnalyzedTimeMs < MIN_FRAME_INTERVAL_MS) {
            imageProxy.close()
            return
        }

        if (!isProcessing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            isProcessing.set(false)
            imageProxy.close()
            return
        }

        lastAnalyzedTimeMs = nowMs
        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

        val task = synchronized(scannerLock) {
            if (isClosed) {
                null
            } else {
                try {
                    scanner.process(inputImage)
                } catch (_: IllegalStateException) {
                    null
                }
            }
        }
        if (task == null) {
            isProcessing.set(false)
            imageProxy.close()
            return
        }

        task
            .addOnSuccessListener { barcodes ->
                if (!isPaused()) {
                    val detected = barcodes.firstNotNullOfOrNull { barcode ->
                        MlKitBarcodeConfig.toScannedCode(barcode, fromGallery = false)
                    }
                    if (detected != null) {
                        onCodeDetected(detected)
                    }
                }
            }
            .addOnCompleteListener {
                imageProxy.close()
                isProcessing.set(false)
            }
    }

    fun close() {
        synchronized(scannerLock) {
            if (!isClosed) {
                isClosed = true
                scanner.close()
            }
        }
    }

    companion object {
        /** ~8 FPS cap keeps detection snappy while dramatically cutting CPU and battery draw. */
        const val MIN_FRAME_INTERVAL_MS = 120L

        /**
         * Decodes either a QR code or a supported 1D barcode from a Photo Picker [Uri]
         * completely offline. Closes the ML Kit scanner when finished.
         */
        suspend fun decodeImageUriOffline(
            context: Context,
            uri: Uri
        ): Result<ScannedCode> = withContext(Dispatchers.IO) {
            val inputImage = try {
                InputImage.fromFilePath(context, uri)
            } catch (exception: IOException) {
                return@withContext Result.failure(
                    IOException("Unable to read the selected image.", exception)
                )
            } catch (exception: SecurityException) {
                return@withContext Result.failure(
                    SecurityException("Permission denied while opening the selected image.", exception)
                )
            } catch (_: OutOfMemoryError) {
                return@withContext Result.failure(
                    IllegalStateException("Selected image is too large to decode in memory.")
                )
            } catch (exception: RuntimeException) {
                return@withContext Result.failure(
                    IllegalArgumentException("Selected image could not be decoded.", exception)
                )
            }

            val galleryScanner = BarcodeScanning.getClient(MlKitBarcodeConfig.galleryScannerOptions())
            suspendCancellableCoroutine { continuation ->
                continuation.invokeOnCancellation {
                    galleryScanner.close()
                }
                galleryScanner.process(inputImage)
                    .addOnSuccessListener { barcodes ->
                        val found = barcodes.firstNotNullOfOrNull { barcode ->
                            MlKitBarcodeConfig.toScannedCode(barcode, fromGallery = true)
                        }
                        if (continuation.isActive) {
                            if (found != null) {
                                continuation.resume(Result.success(found))
                            } else {
                                continuation.resume(
                                    Result.failure(
                                        NoSuchElementException("No QR code or supported barcode found in this image.")
                                    )
                                )
                            }
                        }
                    }
                    .addOnFailureListener { exception ->
                        if (continuation.isActive) {
                            continuation.resume(Result.failure(exception))
                        }
                    }
                    .addOnCompleteListener {
                        galleryScanner.close()
                    }
            }
        }
    }
}
